"""Signed-in API check for the BAYIPTV panel (preview only; needs the dev Clerk key)."""
import json
import os
import urllib.error
import urllib.request

from dotenv import load_dotenv
from pymongo import MongoClient

load_dotenv("/app/backend/.env")
SK = os.environ["CLERK_SECRET_KEY"]
db = MongoClient(os.environ["MONGO_URL"])[os.environ["DB_NAME"]]
B = open("/app/frontend/.env").read().split("=", 1)[1].strip() + "/api"


def bapi(path, body=None, method="POST"):
    req = urllib.request.Request(
        "https://api.clerk.com/v1" + path, data=json.dumps(body).encode() if body is not None else None, method=method,
        headers={"Authorization": "Bearer " + SK, "Content-Type": "application/json", "User-Agent": "emergent-test"})
    return json.load(urllib.request.urlopen(req))


def user(email):
    found = bapi("/users?email_address=" + email.replace("+", "%2B"), method="GET")
    u = found[0] if found else bapi("/users", {"email_address": [email], "password": "Test-pass-12345!", "skip_password_checks": True})
    s = bapi("/sessions", {"user_id": u["id"]})
    return u["id"], bapi(f"/sessions/{s['id']}/tokens", {"expires_in_seconds": 3000})["jwt"]


def call(path, tok=None, method="GET", body=None):
    h = {"Content-Type": "application/json", "User-Agent": "BAYIPTV/2.0 (Android)"}
    if tok:
        h["Authorization"] = "Bearer " + tok
    req = urllib.request.Request(B + path, data=json.dumps(body).encode() if body is not None else None, method=method, headers=h)
    try:
        r = urllib.request.urlopen(req)
        return r.status, json.load(r)
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode()[:160]


def check(label, got, want):
    print(("PASS" if got == want else "FAIL"), label, got if got != want else "")


aid, at = user("admin+clerk_test@example.com")
mid, mt = user("member+clerk_test@example.com")
check("member role", call("/me", mt)[1]["role"], "member")
call("/me", at)
db.users.update_one({"user_id": aid}, {"$set": {"role": "admin", "env": "preview"}})
check("admin role", call("/me", at)[1]["role"], "admin")
check("codes without token", call("/codes")[0], 401)
check("codes as member", call("/codes", mt)[0], 403)
check("create as member", call("/codes", mt, "POST", {"kind": "m3u", "url": "http://x/y.m3u"})[0], 403)
check("users as member", call("/users", mt)[0], 403)
check("xtream missing fields", call("/codes", at, "POST", {"kind": "xtream", "host": "http://h"})[0], 422)
check("bad url scheme", call("/codes", at, "POST", {"kind": "m3u", "url": "ftp://x"})[0], 422)
s, c = call("/codes", at, "POST", {"note": "Ahmet", "kind": "xtream", "host": "http://h:8080", "username": "u", "password": "p", "device_limit": 1, "expires_at": "2099-01-01"})
check("create", s, 200)
code, cid = c["code"], c["id"]
check("activate without device on limited code", call(f"/activate?code={code}")[0], 409)
check("activate d1 (lowercase, dashed)", call(f"/activate?code={code.lower()[:4]}-{code.lower()[4:]}&device=d1"),
      (200, {"name": "Ahmet", "type": "xtream", "host": "http://h:8080", "username": "u", "password": "p"}))
check("activate d1 again", call(f"/activate?code={code}&device=d1")[0], 200)
check("activate d2 over limit", call(f"/activate?code={code}&device=d2")[0], 409)
check("reset devices", call(f"/codes/{cid}/reset-devices", at, "POST")[1]["devices"], [])
check("activate d2 after reset", call(f"/activate?code={code}&device=d2")[0], 200)
check("disable", call(f"/codes/{cid}/active", at, "PATCH", {"active": False})[1]["active"], False)
check("activate disabled", call(f"/activate?code={code}&device=d2")[0], 423)
check("update to expired m3u", call(f"/codes/{cid}", at, "PUT", {"note": "Ahmet", "kind": "m3u", "url": "http://x/y.m3u", "expires_at": "2020-01-01"})[0], 200)
check("activate expired", call(f"/activate?code={code}&device=d2")[0], 410)
call(f"/codes/{cid}", at, "PUT", {"note": "Ahmet", "kind": "m3u", "url": "http://x/y.m3u", "epg": "http://x/e.xml"})
check("activate m3u unlimited", call(f"/activate?code={code}&device=zz"), (200, {"name": "Ahmet", "type": "m3u", "url": "http://x/y.m3u", "epg": "http://x/e.xml"}))
check("activate invalid", call("/activate?code=NOPE1234")[0], 404)
check("list has code", any(x["code"] == code for x in call("/codes", at)[1]), True)
check("users list", sorted(u["role"] for u in call("/users", at)[1]["users"]), ["admin", "member"])
check("demote only admin", call(f"/users/{aid}/role", at, "PATCH", {"role": "member"})[0], 409)
check("delete", call(f"/codes/{cid}", at, "DELETE")[0], 200)
check("activate deleted", call(f"/activate?code={code}")[0], 404)
check("list without deleted", any(x["code"] == code for x in call("/codes", at)[1]), False)
open("/root/ticket", "w").write(bapi("/sign_in_tokens", {"user_id": aid, "expires_in_seconds": 900})["token"])
