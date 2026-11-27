import { useEffect, useState } from 'react';
import Sidebar from './Sidebar';
import logo from './assets/logo.svg';
import './App.css';

const STATUS_LABELS = {
  SCHEDULED: 'Agendada',
  IN_PROGRESS: 'Em andamento',
  COMPLETED: 'Concluída',
  CANCELLED: 'Cancelada',
};
const STATUS_CLASS = {
  SCHEDULED: 'badge badge-blue',
  IN_PROGRESS: 'badge badge-amber',
  COMPLETED: 'badge badge-green',
  CANCELLED: 'badge badge-red',
};

const EMAIL_LABELS = { PENDING: 'Pendente', SENT: 'Enviado', FAILED: 'Falhou' };
const EMAIL_CLASS = {
  PENDING: 'badge badge-amber',
  SENT: 'badge badge-green',
  FAILED: 'badge badge-red',
};

export default function App() {
  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [retrying, setRetrying] = useState(null);

  async function load(silent = false) {
    if (!silent) setLoading(true);
    setError(null);
    try {
      const res = await fetch('/api/consultations');
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const list = await res.json();

      // enrich with patient/doctor names
      const enriched = await Promise.all(
        list.map(async (c) => {
          try {
            const r = await fetch(`/api/consultations/${c.id}/detail`);
            if (!r.ok) throw new Error();
            const d = await r.json();
            return { ...c, patientName: d.patient?.name ?? `#${c.patientId}`,
                            doctorName: d.doctor?.name ?? `#${c.doctorId}` };
          } catch {
            return { ...c, patientName: `#${c.patientId}`, doctorName: `#${c.doctorId}` };
          }
        })
      );
      setRows(enriched);
    } catch (e) {
      setError(e.message);
    } finally {
      if (!silent) setLoading(false);
    }
  }

  useEffect(() => {
    let alive = true;
    load();
    const es = new EventSource('/api/events/consultations');
    es.onmessage = () => { if (alive) load(true); };
    es.onerror = (e) => console.warn('SSE error', e);
    return () => { alive = false; es.close(); };
  }, []);

  async function handleRetry(id) {
    setRetrying(id);
    try {
      const res = await fetch(`/api/consultations/${id}/retry-email`, { method: 'POST' });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      // refresh immediately — status becomes PENDING, then eventually SENT/FAILED
      await load();
      // poll once more after a moment so the consumer's update is picked up
      setTimeout(load, 1500);
    } catch (e) {
      alert('Não foi possível reenviar: ' + e.message);
    } finally {
      setRetrying(null);
    }
  }

  const failedRows = rows.filter((r) => r.emailStatus === 'FAILED');

  return (
    <div className="page">
      <header className="header">
        <img src={logo} alt="MedConsult logo" className="logo" />
        <div>
          <h1 className="title">MedConsult</h1>
          <p className="subtitle">Consultas médicas</p>
        </div>
      </header>

      <div className="layout">
        <Sidebar failedRows={failedRows} onRetry={handleRetry} retrying={retrying} />

        <main className="content">
          {loading && <p className="state">Carregando consultas…</p>}
          {error && <p className="state error">Erro: {error}</p>}
          {!loading && !error && rows.length === 0 && (
            <p className="state">Nenhuma consulta cadastrada.</p>
          )}

          {!loading && !error && rows.length > 0 && (
            <div className="table-wrapper">
              <table className="table">
                <thead>
                  <tr>
                    <th>Paciente</th>
                    <th>Médico</th>
                    <th>Data / Hora</th>
                    <th>Motivo</th>
                    <th>Status</th>
                    <th>E-mail</th>
                  </tr>
                </thead>
                <tbody>
                  {rows.map((r) => (
                    <tr key={r.id}>
                      <td>{r.patientName}</td>
                      <td>{r.doctorName}</td>
                      <td>{formatDateTime(r.scheduledAt)}</td>
                      <td>{r.reason}</td>
                      <td>
                        <span className={STATUS_CLASS[r.status] ?? 'badge'}>
                          {STATUS_LABELS[r.status] ?? r.status}
                        </span>
                      </td>
                      <td>
                        <span className={EMAIL_CLASS[r.emailStatus] ?? 'badge'}>
                          {EMAIL_LABELS[r.emailStatus] ?? r.emailStatus}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </main>
      </div>
    </div>
  );
}

function formatDateTime(value) {
  if (!value) return '—';
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return value;
  return d.toLocaleString('pt-BR', {
    day: '2-digit', month: '2-digit', year: 'numeric',
    hour: '2-digit', minute: '2-digit',
  });
}