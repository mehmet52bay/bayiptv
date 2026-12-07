import os
import re
import secrets
import time
import uuid
from collections import defaultdict, deque
from datetime import datetime, timezone
from pathlib import Path
from typing import List, Literal, Optional

import requests
from dotenv import load_dotenv
from fastapi import APIRouter, Depends, FastAPI, HTTPException, Request
from motor.motor_asyncio import AsyncIOMotorClient
from pydantic import BaseModel, Field, model_validator
from pymongo import ReturnDocument
from starlette.concurrency import run_in_threadpool
from starlette.middleware.cors import CORSMiddleware

load_dotenv(Path(__file__).parent / ".env")

try:
    from backend.clerk_auth import clerk_router, require_user
except ModuleNotFoundError:
    from clerk_auth import clerk_router, require_user

client = AsyncIOMotorClient(os.environ["MONGO_URL"])
db = client[os.environ["DB_NAME"]]

app = FastAPI(title="BAYIPTV Panel")
api_router = APIRouter(prefix="/api")

# ---------- roles ----------
ROLES = ["admin", "member"]
DEFAULT_ROLE = "member"
RETIRED_ROLES = {}
RANK = {r: len(ROLES) - i for i, r in enumerate(ROLES)}
ENV = "live" if os.environ.get("CLERK_PUBLISHABLE_KEY", "").startswith("pk_live_") else "preview"
IN_ENV = {"env": {"$in": [ENV, None]}}


def effective_role(role) -> str:
    role = RETIRED_ROLES.get(role, role)
    return role if role in ROLES else DEFAULT_ROLE


@app.on_event("startup")
async def startup():
    for old, new in RETIRED_ROLES.items():
        await db.users.update_many({"role": old}, {"$set": {"role": new}})
    await db.codes.create_index("code", unique=True)
    await db.codes.create_index("id", unique=True)
    await db.code_events.create_index([("code_id", 1), ("ts", -1)])
    await db.code_events.create_index("ts", expireAfterSeconds=180 * 24 * 3600)


def _clerk_emails(user_id: str) -> list:
    r = requests.get(f"https://api.clerk.com/v1/users/{user_id}", timeout=10,
                     headers={"Authorization": f"Bearer {os.environ['CLERK_SECRET_KEY']}", "User-Agent": "emergent-app"})
    r.raise_for_status()
    return r.json()["email_addresses"]


async def current_member(user: dict = Depends(require_user)) -> dict:
    uid = user["user_id"]
    member = await db.users.find_one({"user_id": uid}, {"_id": 0})
    if member is None or not member.get("role"):
        admins = {e.strip().lower() for e in os.environ.get("ADMIN_EMAIL", "").split(",") if e.strip()}
        try:
            emails = await run_in_threadpool(_clerk_emails, uid)
        except requests.RequestException:
            raise HTTPException(status_code=503, detail="Giriş servisine ulaşılamadı. Biraz sonra tekrar deneyin.")
        is_admin = any(e["email_address"].lower() in admins and (e.get("verification") or {}).get("status") == "verified" for e in emails)
        role = "admin" if is_admin else DEFAULT_ROLE
        email = emails[0]["email_address"] if emails else ""
        await db.users.update_one({"user_id": uid, "role": {"$in": [None, ""]}}, {"$set": {"role": role}})
        member = await db.users.find_one_and_update(
            {"user_id": uid}, {"$setOnInsert": {"user_id": uid, "role": role, "email": email}},
            upsert=True, projection={"_id": 0}, return_document=ReturnDocument.AFTER)
    if member.get("env") != ENV:
        await db.users.update_one({"user_id": uid}, {"$set": {"env": ENV}})
    return {**member, "env": ENV, "role": effective_role(member["role"])}


def require_role(*roles: str):
    async def check(member: dict = Depends(current_member)) -> dict:
        if member["role"] not in roles:
            raise HTTPException(status_code=403, detail="Not allowed")
        return member
    return check


admin_only = require_role("admin")


@api_router.get("/me")
async def me(member: dict = Depends(current_member)):
    return {"user_id": member["user_id"], "email": member.get("email", ""), "role": member["role"]}


@api_router.get("/users")
async def list_users(admin: dict = Depends(admin_only)):
    people = await db.users.find(IN_ENV, {"_id": 0}).to_list(1000)
    return {"roles": [r for r in ROLES if RANK[r] <= RANK[admin["role"]]],
            "users": [{"user_id": p["user_id"], "email": p.get("email", ""), "role": effective_role(p.get("role"))} for p in people]}


class RoleIn(BaseModel):
    role: str


@api_router.patch("/users/{user_id}/role")
async def set_role(user_id: str, body: RoleIn, admin: dict = Depends(admin_only)):
    if body.role not in ROLES or RANK[body.role] > RANK[admin["role"]]:
        raise HTTPException(status_code=403, detail="Not allowed")
    target = await db.users.find_one({"user_id": user_id, **IN_ENV}, {"_id": 0})
    if target is None:
        raise HTTPException(status_code=404, detail="Not found")
    if (effective_role(target.get("role")) == "admin" and body.role != "admin"
            and await db.users.count_documents({"role": "admin", **IN_ENV}) <= 1):
        raise HTTPException(status_code=409, detail="Keep at least one admin")
    await db.users.update_one({"user_id": user_id}, {"$set": {"role": body.role}})
    return {"user_id": user_id, "role": body.role}


# ---------- activation codes ----------
ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
LIVE = {"deleted_at": None}


class Device(BaseModel):
    id: str
    first_seen: str
    last_seen: str
    ip: str = ""
    model: str = ""
    count: int = 1


class CodeIn(BaseModel):
    note: str = Field(default="", max_length=200)
    kind: Literal["xtream", "m3u"]
    host: str = Field(default="", max_length=500)
    username: str = Field(default="", max_length=200)
    password: str = Field(default="", max_length=200)
    url: str = Field(default="", max_length=2000)
    epg: str = Field(default="", max_length=2000)
    expires_at: Optional[str] = Field(default=None, pattern=r"^\d{4}-\d{2}-\d{2}$")
    device_limit: int = Field(default=0, ge=0, le=100)
    active: bool = True

    @model_validator(mode="after")
    def check_source(self):
        for name in ("note", "host", "username", "password", "url", "epg"):
            setattr(self, name, getattr(self, name).strip())
        if self.kind == "xtream":
            if not (self.host and self.username and self.password):
                raise ValueError("Xtream için sunucu, kullanıcı adı ve şifre gerekli")
            self.url = self.epg = ""
        else:
            if not self.url:
                raise ValueError("M3U bağlantısı gerekli")
            self.host = self.username = self.password = ""
        for link in (self.host, self.url, self.epg):
            if link and not re.match(r"^https?://", link, re.I):
                raise ValueError("Adresler http:// veya https:// ile başlamalı")
        return self


class CodeOut(CodeIn):
    id: str
    code: str
    created_at: str
    devices: List[Device] = []
    last_used_at: Optional[str] = None
    blocked_count: int = 0
    last_blocked_at: Optional[str] = None

    @model_validator(mode="after")
    def check_source(self):
        return self


def now_iso() -> str:
    return datetime.now(timezone.utc).isoformat()


@api_router.get("/codes", response_model=List[CodeOut])
async def list_codes(_: dict = Depends(admin_only)):
    docs = await db.codes.find(LIVE, {"_id": 0}).sort("created_at", -1).to_list(5000)
    return [CodeOut(**d) for d in docs]


@api_router.post("/codes", response_model=CodeOut)
async def create_code(body: CodeIn, _: dict = Depends(admin_only)):
    for _attempt in range(5):
        code = "".join(secrets.choice(ALPHABET) for _ in range(8))
        if await db.codes.find_one({"code": code}, {"_id": 1}) is None:
            break
    doc = CodeOut(**body.model_dump(), id=str(uuid.uuid4()), code=code, created_at=now_iso(), devices=[])
    await db.codes.insert_one(doc.model_dump())
    return doc


@api_router.put("/codes/{code_id}", response_model=CodeOut)
async def update_code(code_id: str, body: CodeIn, _: dict = Depends(admin_only)):
    doc = await db.codes.find_one_and_update({"id": code_id, **LIVE}, {"$set": body.model_dump()},
                                             projection={"_id": 0}, return_document=ReturnDocument.AFTER)
    if doc is None:
        raise HTTPException(status_code=404, detail="Not found")
    return CodeOut(**doc)


class ActiveIn(BaseModel):
    active: bool


@api_router.patch("/codes/{code_id}/active", response_model=CodeOut)
async def set_active(code_id: str, body: ActiveIn, _: dict = Depends(admin_only)):
    doc = await db.codes.find_one_and_update({"id": code_id, **LIVE}, {"$set": {"active": body.active}},
                                             projection={"_id": 0}, return_document=ReturnDocument.AFTER)
    if doc is None:
        raise HTTPException(status_code=404, detail="Not found")
    return CodeOut(**doc)


@api_router.post("/codes/{code_id}/reset-devices", response_model=CodeOut)
async def reset_devices(code_id: str, _: dict = Depends(admin_only)):
    doc = await db.codes.find_one_and_update({"id": code_id, **LIVE}, {"$set": {"devices": [], "blocked_count": 0, "last_blocked_at": None}},
                                             projection={"_id": 0}, return_document=ReturnDocument.AFTER)
    if doc is None:
        raise HTTPException(status_code=404, detail="Not found")
    return CodeOut(**doc)


@api_router.delete("/codes/{code_id}")
async def delete_code(code_id: str, _: dict = Depends(admin_only)):
    gone = await db.codes.update_one({"id": code_id, **LIVE}, {"$set": {"deleted_at": now_iso(), "active": False}})
    if gone.matched_count == 0:
        raise HTTPException(status_code=404, detail="Not found")
    return {"ok": True}


# ---------- public endpoint used by the Android app ----------
_hits = defaultdict(deque)


def _throttle(request: Request):
    ip = _ip(request)
    now = time.time()
    q = _hits[ip]
    while q and now - q[0] > 60:
        q.popleft()
    if len(q) >= 20:
        raise HTTPException(status_code=429, detail="Too many attempts")
    q.append(now)
    if len(_hits) > 10000:
        _hits.clear()


def _ip(request: Request) -> str:
    return (request.headers.get("x-forwarded-for", "").split(",")[0].strip()
            or (request.client.host if request.client else ""))


async def _log(doc: dict, device: str, model: str, ip: str, result: str):
    now = datetime.now(timezone.utc)
    await db.code_events.insert_one({"code_id": doc["id"], "ts": now, "at": now.isoformat(), "device": device,
                                     "model": model, "ip": ip, "result": result})
    if result == "ok":
        await db.codes.update_one({"id": doc["id"]}, {"$set": {"last_used_at": now.isoformat()}})
    elif result == "device_limit":
        await db.codes.update_one({"id": doc["id"]}, {"$inc": {"blocked_count": 1}, "$set": {"last_blocked_at": now.isoformat()}})


@api_router.get("/activate")
async def activate(request: Request, code: str = "", device: str = "", model: str = ""):
    _throttle(request)
    normalized = re.sub(r"[^A-Z0-9]", "", code.upper())
    device = re.sub(r"[^A-Za-z0-9_-]", "", device)[:64]
    model = re.sub(r"[^\w .()+-]", "", model)[:60].strip()
    ip = _ip(request)
    doc = await db.codes.find_one({"code": normalized, **LIVE}, {"_id": 0}) if normalized else None
    if doc is None:
        raise HTTPException(status_code=404, detail="invalid")
    if not doc.get("active", True):
        await _log(doc, device, model, ip, "disabled")
        raise HTTPException(status_code=423, detail="disabled")
    if doc.get("expires_at") and datetime.now(timezone.utc).date().isoformat() > doc["expires_at"]:
        await _log(doc, device, model, ip, "expired")
        raise HTTPException(status_code=410, detail="expired")
    limit = doc.get("device_limit", 0)
    if limit > 0 and not device:
        raise HTTPException(status_code=409, detail="device required")
    if device:
        stamp = now_iso()
        seen = await db.codes.update_one(
            {"id": doc["id"], "devices.id": device},
            {"$set": {"devices.$.last_seen": stamp, "devices.$.ip": ip, "devices.$.model": model}, "$inc": {"devices.$.count": 1}})
        if seen.matched_count == 0:
            room = {f"devices.{(limit if limit > 0 else 100) - 1}": {"$exists": False}}
            added = await db.codes.update_one(
                {"id": doc["id"], "devices.id": {"$ne": device}, **room},
                {"$push": {"devices": {"id": device, "first_seen": stamp, "last_seen": stamp, "ip": ip, "model": model, "count": 1}}})
            if added.modified_count == 0 and limit > 0:
                await _log(doc, device, model, ip, "device_limit")
                raise HTTPException(status_code=409, detail="device limit")
    await _log(doc, device, model, ip, "ok")
    name = doc.get("note") or "BAYIPTV"
    if doc["kind"] == "xtream":
        return {"name": name, "type": "xtream", "host": doc["host"], "username": doc["username"], "password": doc["password"]}
    return {"name": name, "type": "m3u", "url": doc["url"], "epg": doc.get("epg", "")}


class Event(BaseModel):
    at: str
    device: str = ""
    model: str = ""
    ip: str = ""
    result: str


@api_router.get("/codes/{code_id}/usage", response_model=List[Event])
async def code_usage(code_id: str, _: dict = Depends(admin_only)):
    if await db.codes.find_one({"id": code_id, **LIVE}, {"_id": 1}) is None:
        raise HTTPException(status_code=404, detail="Not found")
    docs = await db.code_events.find({"code_id": code_id}, {"_id": 0}).sort("ts", -1).to_list(100)
    return [Event(**d) for d in docs]


app.include_router(api_router)
app.include_router(clerk_router)
app.add_middleware(
    CORSMiddleware,
    allow_origins=os.environ["CORS_ORIGINS"].split(","),
    allow_methods=["*"],
    allow_headers=["*"],
)


@app.on_event("shutdown")
async def shutdown():
    client.close()
