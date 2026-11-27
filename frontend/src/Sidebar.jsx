import { useState } from 'react';

export default function Sidebar({ failedRows, onRetry, retrying }) {
  return (
    <aside className="sidebar">
      <h2 className="sidebar-title">Falhas de envio</h2>

      {failedRows.length === 0 && (
        <p className="sidebar-empty">Nenhuma falha pendente ✓</p>
      )}

      {failedRows.map((r) => (
        <div key={r.id} className="sidebar-card">
          <div className="sidebar-card-title">
            #{r.id} — {r.patientName}
          </div>
          <div className="sidebar-card-sub">{r.reason}</div>
          <button
            className="retry-btn"
            disabled={retrying === r.id}
            onClick={() => onRetry(r.id)}
          >
            {retrying === r.id ? 'Reenviando…' : 'Reenviar e-mail'}
          </button>
        </div>
      ))}
    </aside>
  );
}