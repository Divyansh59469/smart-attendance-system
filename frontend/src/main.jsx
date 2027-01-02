import { useState } from 'react'
import { createRoot } from 'react-dom/client'
import { api } from './api'
import { Form } from './ui'
import { Attendance, Audit, Employees, Leave, Payroll } from './pages'
import { Clock, Dashboard } from './Dashboard'
import { Footer, Profile } from './Profile'
import './style.css'
import './theme.css'

const pages = { Dashboard, Attendance, Leave, Payroll, Employees, 'Audit logs': Audit, Profile }
const icons = {
  Dashboard: 'M3 3h8v8H3zM13 3h8v5h-8zM13 11h8v10h-8zM3 14h8v7H3z',
  Attendance: 'M12 3a9 9 0 100 18 9 9 0 000-18zM12 7v5l3 2',
  Leave: 'M4 5h16v16H4zM4 10h16M8 3v4M16 3v4',
  Payroll: 'M3 6h18v12H3zM12 9a3 3 0 100 6 3 3 0 000-6z',
  Employees: 'M9 11a4 4 0 100-8 4 4 0 000 8zM2 21c0-4 3-7 7-7s7 3 7 7M17 4a4 4 0 010 7M18 14c3 1 4 4 4 7',
  Profile: 'M12 12a4 4 0 100-8 4 4 0 000 8zM4 21c0-4 4-6 8-6s8 2 8 6',
  'Audit logs': 'M6 3h9l4 4v14H6zM9 11h7M9 15h7',
}
const Icon = ({ name }) => <svg viewBox="0 0 24 24" aria-hidden="true"><path d={icons[name]} /></svg>

function App() {
  const [role, setRole] = useState(sessionStorage.getItem('role'))
  const [tab, setTab] = useState('Dashboard')
  if (!role) return (
    <div className="login">
      <section className="hero">
        <h1>Smart Attendance</h1>
        <p>Check in, apply for leave and track payroll in one place.</p>
        <Clock />
      </section>
      <section className="signin">
        <h2>Welcome back</h2>
        <p className="note">Log in to continue.</p>
        <Form button="Log in" fields={[{ name: 'username', label: 'Username' }, { name: 'password', label: 'Password', type: 'password' }]}
          onSubmit={async (v) => {
            const r = await api('/api/auth/login', 'POST', v)
            sessionStorage.setItem('token', r.token)
            sessionStorage.setItem('role', r.role)
            setRole(r.role)
          }} />
        <p className="note">The first login can take a minute while the server wakes up.</p>
      </section>
    </div>
  )
  const tabs = Object.keys(pages).filter((t) =>
    t === 'Employees' ? ['ADMIN', 'HR'].includes(role) : t === 'Audit logs' ? role === 'ADMIN' : true)
  const Page = pages[tab]
  return (
    <div className="shell">
      <nav>
        <div className="brand">Smart Attendance</div>
        <div className="role">Signed in as {role === 'HR' ? 'HR' : role.toLowerCase()}</div>
        {tabs.map((t) => <button key={t} className={t === tab ? 'on' : ''} onClick={() => setTab(t)}><Icon name={t} />{t}</button>)}
        <button className="out" onClick={() => { sessionStorage.clear(); location.reload() }}>Log out</button>
      </nav>
      <div className="page">
        <main key={tab}><Page role={role} go={setTab} /></main>
        <Footer />
      </div>
    </div>
  )
}

createRoot(document.getElementById('root')).render(<App />)
