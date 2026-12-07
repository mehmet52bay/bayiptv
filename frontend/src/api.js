import { useCallback } from "react";
import { useAuth } from "@clerk/react";

export const BACKEND_URL = import.meta.env.REACT_APP_BACKEND_URL;

export function useApi() {
  const { getToken } = useAuth();
  return useCallback(async (path, { method = "GET", body } = {}) => {
    const res = await fetch(`${BACKEND_URL}/api${path}`, {
      method,
      headers: { Authorization: `Bearer ${await getToken()}`, ...(body ? { "Content-Type": "application/json" } : {}) },
      body: body ? JSON.stringify(body) : undefined,
    });
    const data = await res.json().catch(() => null);
    if (!res.ok) {
      const detail = data?.detail;
      const message = Array.isArray(detail) ? detail.map((d) => d.msg.replace(/^Value error, /, "")).join(" · ") : detail;
      throw Object.assign(new Error(message || `Hata ${res.status}`), { status: res.status });
    }
    return data;
  }, [getToken]);
}
