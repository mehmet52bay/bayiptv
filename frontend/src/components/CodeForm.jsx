import { useState } from "react";

const empty = { note: "", kind: "xtream", host: "", username: "", password: "", url: "", epg: "", expires_at: "", device_limit: 0, active: true };

export default function CodeForm({ initial, onClose, onSave }) {
  const [form, setForm] = useState({ ...empty, ...initial, expires_at: initial.expires_at || "" });
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });

  const submit = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError("");
    try {
      const { note, kind, host, username, password, url, epg, expires_at, device_limit, active } = form;
      await onSave({ note, kind, host, username, password, url, epg, expires_at: expires_at || null, device_limit: Number(device_limit) || 0, active });
    } catch (err) {
      setError(err.message);
      setBusy(false);
    }
  };

  return (
    <div className="modal-backdrop" onMouseDown={(e) => e.target === e.currentTarget && onClose()} data-testid="code-form-modal">
      <form className="modal" onSubmit={submit}>
        <h2>{initial.id ? "Kodu düzenle" : "Yeni aktivasyon kodu"}</h2>

        <label>Müşteri notu
          <input value={form.note} onChange={set("note")} placeholder="Örn. Ahmet Y. – 12 aylık" maxLength={200} data-testid="code-form-note" />
        </label>

        <div className="segmented" role="radiogroup">
          <button type="button" className={form.kind === "xtream" ? "on" : ""} onClick={() => setForm({ ...form, kind: "xtream" })} data-testid="code-form-kind-xtream">Xtream bilgisi</button>
          <button type="button" className={form.kind === "m3u" ? "on" : ""} onClick={() => setForm({ ...form, kind: "m3u" })} data-testid="code-form-kind-m3u">M3U bağlantısı</button>
        </div>

        {form.kind === "xtream" ? (
          <>
            <label>Sunucu adresi
              <input value={form.host} onChange={set("host")} placeholder="http://sunucu:port" data-testid="code-form-host" />
            </label>
            <div className="pair">
              <label>Kullanıcı adı
                <input value={form.username} onChange={set("username")} autoComplete="off" data-testid="code-form-username" />
              </label>
              <label>Şifre
                <input value={form.password} onChange={set("password")} autoComplete="off" data-testid="code-form-password" />
              </label>
            </div>
          </>
        ) : (
          <>
            <label>M3U bağlantısı
              <input value={form.url} onChange={set("url")} placeholder="http://…/liste.m3u" data-testid="code-form-url" />
            </label>
            <label>Yayın akışı bağlantısı (isteğe bağlı)
              <input value={form.epg} onChange={set("epg")} placeholder="http://…/epg.xml" data-testid="code-form-epg" />
            </label>
          </>
        )}

        <div className="pair">
          <label>Bitiş tarihi (boş = süresiz)
            <input type="date" value={form.expires_at} onChange={set("expires_at")} data-testid="code-form-expires" />
          </label>
          <label>Cihaz sınırı (0 = sınırsız)
            <input type="number" min="0" max="100" value={form.device_limit} onChange={set("device_limit")} data-testid="code-form-device-limit" />
          </label>
        </div>

        {error && <p className="notice error" data-testid="code-form-error">{error}</p>}

        <div className="modal-actions">
          <button type="button" className="ghost" onClick={onClose} data-testid="code-form-cancel">Vazgeç</button>
          <button type="submit" className="primary" disabled={busy} data-testid="code-form-save">{busy ? "Kaydediliyor…" : "Kaydet"}</button>
        </div>
      </form>
    </div>
  );
}
