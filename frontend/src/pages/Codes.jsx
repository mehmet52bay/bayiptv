import { useCallback, useEffect, useMemo, useState } from "react";
import { Copy, History, Pencil, Plus, RotateCcw, Trash2, TriangleAlert } from "lucide-react";
import { BACKEND_URL, useApi } from "@/api";
import CodeForm from "@/components/CodeForm";
import UsageModal from "@/components/UsageModal";

const pretty = (code) => `${code.slice(0, 4)}-${code.slice(4)}`;
const today = () => new Date().toISOString().slice(0, 10);

function ago(iso) {
  if (!iso) return null;
  const min = Math.floor((Date.now() - new Date(iso).getTime()) / 60000);
  if (min < 1) return "az önce";
  if (min < 60) return `${min} dk önce`;
  if (min < 1440) return `${Math.floor(min / 60)} sa önce`;
  return `${Math.floor(min / 1440)} gün önce`;
}

function status(c) {
  if (!c.active) return ["Durduruldu", "off"];
  if (c.expires_at && today() > c.expires_at) return ["Süresi doldu", "expired"];
  return ["Aktif", "on"];
}

function source(c) {
  try {
    return `${c.kind === "xtream" ? "Xtream" : "M3U"} · ${new URL(c.kind === "xtream" ? c.host : c.url).host}`;
  } catch {
    return c.kind;
  }
}

export default function Codes() {
  const api = useApi();
  const [codes, setCodes] = useState(null);
  const [query, setQuery] = useState("");
  const [editing, setEditing] = useState(null);
  const [usageId, setUsageId] = useState(null);
  const [message, setMessage] = useState("");
  const activationUrl = `${BACKEND_URL}/api/activate`;

  const load = useCallback(() => api("/codes").then(setCodes).catch((e) => setMessage(e.message)), [api]);
  useEffect(() => { load(); }, [load]);

  const act = async (fn, done) => {
    try {
      await fn();
      setMessage(done || "");
      await load();
    } catch (e) {
      setMessage(e.message);
    }
  };

  const copy = (text, label) => navigator.clipboard.writeText(text).then(() => setMessage(`${label} kopyalandı`), () => setMessage(text));

  const shown = useMemo(() => {
    const q = query.trim().toLowerCase();
    return (codes || []).filter((c) => !q || c.code.toLowerCase().includes(q.replace("-", "")) || c.note.toLowerCase().includes(q));
  }, [codes, query]);

  return (
    <section>
      <div className="endpoint" data-testid="activation-url-box">
        <div>
          <small>Uygulamanın kullanacağı aktivasyon adresi</small>
          <code data-testid="activation-url">{activationUrl}</code>
        </div>
        <button className="ghost" onClick={() => copy(activationUrl, "Adres")} data-testid="copy-activation-url"><Copy size={15} /> Kopyala</button>
      </div>

      <div className="toolbar">
        <h1>Aktivasyon kodları</h1>
        <input placeholder="Kod veya müşteri ara" value={query} onChange={(e) => setQuery(e.target.value)} data-testid="codes-search" />
        <button className="primary" onClick={() => setEditing({})} data-testid="new-code-button"><Plus size={16} /> Yeni kod</button>
      </div>

      {message && <p className="notice" data-testid="codes-message">{message}</p>}
      {codes === null && <p className="muted">Yükleniyor…</p>}
      {codes && shown.length === 0 && <p className="muted" data-testid="codes-empty">Henüz kod yok. “Yeni kod” ile ilk kodu oluşturun.</p>}

      {shown.length > 0 && (
        <div className="table-wrap">
          <table data-testid="codes-table">
            <thead>
              <tr><th>Kod</th><th>Müşteri notu</th><th>Liste</th><th>Bitiş</th><th>Cihaz</th><th>Son kullanım</th><th>Durum</th><th /></tr>
            </thead>
            <tbody>
              {shown.map((c) => {
                const [label, tone] = status(c);
                return (
                  <tr key={c.id} data-testid={`code-row-${c.code}`}>
                    <td>
                      <button className="code" onClick={() => copy(pretty(c.code), "Kod")} title="Kopyala" data-testid={`code-copy-${c.code}`}>
                        {pretty(c.code)} <Copy size={13} />
                      </button>
                    </td>
                    <td data-testid={`code-note-${c.code}`}>{c.note || <span className="muted">—</span>}</td>
                    <td className="muted">{source(c)}</td>
                    <td>{c.expires_at || <span className="muted">Süresiz</span>}</td>
                    <td data-testid={`code-devices-${c.code}`}>
                      {c.devices.length} / {c.device_limit || "∞"}
                      {c.devices.length > 0 && (
                        <button className="icon" title="Cihazları sıfırla" onClick={() => act(() => api(`/codes/${c.id}/reset-devices`, { method: "POST" }), "Cihazlar sıfırlandı")} data-testid={`code-reset-${c.code}`}>
                          <RotateCcw size={14} />
                        </button>
                      )}
                    </td>
                    <td>
                      <button className="link" onClick={() => setUsageId(c.id)} title="Kullanım geçmişi" data-testid={`code-usage-${c.code}`}>
                        <History size={14} /> {ago(c.last_used_at) || "Hiç kullanılmadı"}
                        {c.blocked_count > 0 && <span className="warn" title={`${c.blocked_count} giriş denemesi cihaz sınırı nedeniyle reddedildi`} data-testid={`code-blocked-${c.code}`}><TriangleAlert size={13} /> {c.blocked_count}</span>}
                      </button>
                    </td>
                    <td>
                      <button className={`status ${tone}`} onClick={() => act(() => api(`/codes/${c.id}/active`, { method: "PATCH", body: { active: !c.active } }))} title={c.active ? "Durdur" : "Yeniden aç"} data-testid={`code-toggle-${c.code}`}>
                        {label}
                      </button>
                    </td>
                    <td className="actions">
                      <button className="icon" title="Düzenle" onClick={() => setEditing(c)} data-testid={`code-edit-${c.code}`}><Pencil size={15} /></button>
                      <button className="icon danger" title="Sil" onClick={() => window.confirm(`${pretty(c.code)} silinsin mi?`) && act(() => api(`/codes/${c.id}`, { method: "DELETE" }), "Kod silindi")} data-testid={`code-delete-${c.code}`}><Trash2 size={15} /></button>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}

      {usageId && codes?.some((c) => c.id === usageId) && (
        <UsageModal code={codes.find((c) => c.id === usageId)} onClose={() => setUsageId(null)} />
      )}

      {editing && (
        <CodeForm
          initial={editing}
          onClose={() => setEditing(null)}
          onSave={async (body) => {
            const saved = await api(editing.id ? `/codes/${editing.id}` : "/codes", { method: editing.id ? "PUT" : "POST", body });
            setEditing(null);
            setMessage(editing.id ? "Kod güncellendi" : `Yeni kod: ${pretty(saved.code)}`);
            await load();
          }}
        />
      )}
    </section>
  );
}
