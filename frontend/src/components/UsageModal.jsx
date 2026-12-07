import { useEffect, useState } from "react";
import { X } from "lucide-react";
import { useApi } from "@/api";

const when = (iso) => (iso ? new Date(iso).toLocaleString("tr-TR", { dateStyle: "short", timeStyle: "short" }) : "—");
const results = { ok: ["Giriş yapıldı", "on"], device_limit: ["Cihaz sınırı – reddedildi", "expired"], expired: ["Süresi dolmuş", "off"], disabled: ["Durdurulmuş", "off"] };

export default function UsageModal({ code, onClose }) {
  const api = useApi();
  const [events, setEvents] = useState(null);
  const [error, setError] = useState("");

  useEffect(() => {
    api(`/codes/${code.id}/usage`).then(setEvents).catch((e) => setError(e.message));
  }, [api, code.id]);

  const ips = new Set(code.devices.map((d) => d.ip).filter(Boolean));

  return (
    <div className="modal-backdrop" onMouseDown={(e) => e.target === e.currentTarget && onClose()} data-testid="usage-modal">
      <div className="modal wide">
        <div className="modal-head">
          <h2>Kullanım geçmişi · <span className="code">{code.code.slice(0, 4)}-{code.code.slice(4)}</span></h2>
          <button className="icon" onClick={onClose} title="Kapat" data-testid="usage-close"><X size={18} /></button>
        </div>
        <p className="muted" data-testid="usage-summary">
          {code.note || "Not yok"} · {code.devices.length} cihaz · {ips.size} farklı IP adresi · son kullanım {when(code.last_used_at)}
        </p>
        {code.blocked_count > 0 && (
          <p className="notice error" data-testid="usage-blocked">
            Cihaz sınırı nedeniyle {code.blocked_count} giriş denemesi reddedildi (son: {when(code.last_blocked_at)}). Kod başka cihazlarda da denenmiş.
          </p>
        )}

        <h3>Cihazlar</h3>
        {code.devices.length === 0 ? <p className="muted" data-testid="usage-no-devices">Bu kod henüz hiçbir cihazda kullanılmadı.</p> : (
          <div className="table-wrap flat">
            <table data-testid="usage-devices">
              <thead><tr><th>Cihaz</th><th>İlk giriş</th><th>Son giriş</th><th>IP adresi</th><th>Giriş sayısı</th></tr></thead>
              <tbody>
                {code.devices.map((d) => (
                  <tr key={d.id} data-testid={`usage-device-${d.id}`}>
                    <td>{d.model || "Bilinmeyen cihaz"}<br /><small className="muted">{d.id.slice(0, 10)}</small></td>
                    <td>{when(d.first_seen)}</td>
                    <td>{when(d.last_seen)}</td>
                    <td>{d.ip || "—"}</td>
                    <td>{d.count}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        <h3>Son hareketler</h3>
        {error && <p className="notice error" data-testid="usage-error">{error}</p>}
        {events === null && !error && <p className="muted">Yükleniyor…</p>}
        {events?.length === 0 && <p className="muted" data-testid="usage-no-events">Kayıtlı hareket yok.</p>}
        {events?.length > 0 && (
          <div className="table-wrap flat scroll">
            <table data-testid="usage-events">
              <thead><tr><th>Zaman</th><th>Sonuç</th><th>Cihaz</th><th>IP adresi</th></tr></thead>
              <tbody>
                {events.map((e, i) => {
                  const [label, tone] = results[e.result] || [e.result, "off"];
                  return (
                    <tr key={i} data-testid={`usage-event-${i}`}>
                      <td>{when(e.at)}</td>
                      <td><span className={`status ${tone}`}>{label}</span></td>
                      <td>{e.model || "Bilinmeyen cihaz"} <small className="muted">{e.device.slice(0, 10)}</small></td>
                      <td>{e.ip || "—"}</td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
        <p className="muted small">Hareketler 180 gün saklanır. “Cihazları sıfırla” cihaz listesini ve reddedilen deneme sayacını temizler.</p>
      </div>
    </div>
  );
}
