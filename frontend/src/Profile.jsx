import { useLoad } from './ui'
import './profile.css'

function session() {
  try {
    const part = sessionStorage.getItem('token').split('.')[1]
    return JSON.parse(atob(part.replace(/-/g, '+').replace(/_/g, '/')))
  } catch { return {} }
}

export function Profile({ role }) {
  const own = role !== 'ADMIN'
  const [data, error] = useLoad(own ? '/api/payroll/me' : null)
  const me = [data].flat()[0]
  const { sub, exp } = session()
  const name = me?.name || sub || 'User'
  const details = [
    ['Username', sub],
    ['Role', role === 'HR' ? 'HR' : role[0] + role.slice(1).toLowerCase()],
    ...(me ? [['Employee ID', me.employeeCode], ['Monthly salary', `₹${Number(me.salary).toLocaleString('en-IN')}`]] : []),
    ['Signed in until', exp ? new Date(exp * 1000).toLocaleString('en-IN') : '-'],
  ]
  return (<>
    <h2>My profile</h2>
    {error && <p className="error">{error}</p>}
    <div className="profile">
      <header>
        <div className="avatar">{name.slice(0, 1).toUpperCase()}</div>
        <h3>{name}</h3>
      </header>
      <dl>{details.map(([k, v]) => <div key={k}><dt>{k}</dt><dd>{v}</dd></div>)}</dl>
    </div>
  </>)
}

export const Footer = () => (
  <footer>
    <div className="foot-inner">
    <div className="foot-grid">
      <div>
        <strong>Smart Attendance</strong>
        <p>Attendance, leave and payroll in one place.</p>
      </div>
      <div>
        <h4>Features</h4>
        <p>Check-in and check-out<br />Leave approvals<br />Payroll reports</p>
      </div>
      <div>
        <h4>Built with</h4>
        <ul>{['React', 'Spring Boot', 'PostgreSQL', 'Docker'].map((t) => <li key={t}>{t}</li>)}</ul>
        <a href="https://github.com/Divyansh59469/smart-attendance-system" target="_blank" rel="noreferrer">View source on GitHub</a>
      </div>
    </div>
    <div className="foot-end">
      <span>© {new Date().getFullYear()} Divyansh Kumar Divya</span>
      <span>Fingerprint scanning is simulated. No biometric data is read.</span>
    </div>
    </div>
  </footer>
)
