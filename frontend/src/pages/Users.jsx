import { useCallback, useEffect, useState } from "react";
import { useApi } from "@/api";

const roleNames = { admin: "Yönetici", member: "Erişimi yok" };

export default function Users({ me }) {
  const api = useApi();
  const [data, setData] = useState(null);
  const [message, setMessage] = useState("");

  const load = useCallback(() => api("/users").then(setData).catch((e) => setMessage(e.message)), [api]);
  useEffect(() => { load(); }, [load]);

  const change = async (userId, role) => {
    try {
      await api(`/users/${userId}/role`, { method: "PATCH", body: { role } });
      setMessage("Rol güncellendi");
    } catch (e) {
      setMessage(e.status === 409 ? "En az bir yönetici kalmalı" : e.message);
    }
    load();
  };

  return (
    <section>
      <div className="toolbar"><h1>Kullanıcılar</h1></div>
      <p className="muted">Panele giriş yapan hesaplar. Yalnızca “Yönetici” olanlar kodları görebilir ve yönetebilir.</p>
      {message && <p className="notice" data-testid="users-message">{message}</p>}
      {data && (
        <div className="table-wrap">
          <table data-testid="users-table">
            <thead><tr><th>E-posta</th><th>Rol</th></tr></thead>
            <tbody>
              {data.users.map((u) => (
                <tr key={u.user_id} data-testid={`user-row-${u.user_id}`}>
                  <td>{u.email || u.user_id}{u.user_id === me.user_id && <span className="muted"> (siz)</span>}</td>
                  <td>
                    <select value={u.role} onChange={(e) => change(u.user_id, e.target.value)} data-testid={`user-role-${u.user_id}`}>
                      {data.roles.map((r) => <option key={r} value={r}>{roleNames[r] || r}</option>)}
                    </select>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
