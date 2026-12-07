import { useEffect, useState } from "react";
import { BrowserRouter, NavLink, Navigate, Route, Routes } from "react-router-dom";
import { Show, SignIn, SignUp, UserButton } from "@clerk/react";
import ClerkAuthProvider, { BASE } from "@/components/auth/ClerkAuthProvider";
import { useApi } from "@/api";
import Codes from "@/pages/Codes";
import Users from "@/pages/Users";

function AuthPage({ children }) {
  return (
    <div className="auth-page" data-testid="auth-page">
      <div className="auth-brand">BAYIPTV <span>Panel</span></div>
      {children}
    </div>
  );
}

function Shell() {
  const api = useApi();
  const [me, setMe] = useState(null);
  const [error, setError] = useState("");

  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    setError("");
    api("/me").then(setMe).catch((e) => setError(e.message));
  }, [api, attempt]);

  return (
    <div className="shell">
      <header className="topbar">
        <div className="brand" data-testid="panel-brand">BAYIPTV <span>Panel</span></div>
        {me?.role === "admin" && (
          <nav>
            <NavLink to="/" end data-testid="nav-codes">Aktivasyon kodları</NavLink>
            <NavLink to="/users" data-testid="nav-users">Kullanıcılar</NavLink>
          </nav>
        )}
        <div className="spacer" />
        <UserButton />
      </header>
      <main>
        {error && (
          <p className="notice error" data-testid="shell-error">
            {error} <button className="ghost" onClick={() => setAttempt(attempt + 1)} data-testid="shell-retry">Tekrar dene</button>
          </p>
        )}
        {!me && !error && <p className="muted" data-testid="shell-loading">Yükleniyor…</p>}
        {me && me.role !== "admin" && (
          <div className="notice" data-testid="no-access">
            <h2>Bu panele erişiminiz yok</h2>
            <p>{me.email} hesabı yönetici olarak tanımlı değil. Yönetici hesabıyla giriş yapın.</p>
          </div>
        )}
        {me?.role === "admin" && (
          <Routes>
            <Route path="/" element={<Codes />} />
            <Route path="/users" element={<Users me={me} />} />
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        )}
      </main>
    </div>
  );
}

export default function App() {
  return (
    <BrowserRouter basename={BASE}>
      <ClerkAuthProvider>
        <Routes>
          <Route path="/sign-in/*" element={<AuthPage><SignIn routing="path" path={`${BASE}/sign-in`} signUpUrl={`${BASE}/sign-up`} withSignUp /></AuthPage>} />
          <Route path="/sign-up/*" element={<AuthPage><SignUp routing="path" path={`${BASE}/sign-up`} signInUrl={`${BASE}/sign-in`} /></AuthPage>} />
          <Route
            path="/*"
            element={
              <>
                <Show when="signed-in"><Shell /></Show>
                <Show when="signed-out"><Navigate to="/sign-in" replace /></Show>
              </>
            }
          />
        </Routes>
      </ClerkAuthProvider>
    </BrowserRouter>
  );
}
