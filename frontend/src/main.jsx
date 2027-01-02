import { useState } from 'react'
import { createRoot } from 'react-dom/client'
import { api } from './api'
import { Form } from './ui'
import { Attendance, Audit, Employees, Leave, Payroll } from './pages'
import './style.css'

const pages = { Attendance, Leave, Payroll, Employees, 'Audit logs': Audit }

function App() {
  const [role, setRole] = useState(sessionStorage.getItem('role'))
  const [tab, setTab] = useState('Attendance')
  if (!role) return (
    <div className="login">
      <section className="hero">
        <h1>Smart Attendance</h1>
        <p>Check in, apply for leave and track payroll in one place.</p>
      </section>
      <section className="signin">
        <h2>Log in</h2>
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
        {tabs.map((t) => <button key={t} className={t === tab ? 'on' : ''} onClick={() => setTab(t)}>{t}</button>)}
        <button className="out" onClick={() => { sessionStorage.clear(); location.reload() }}>Log out</button>
      </nav>
      <main><Page role={role} /></main>
    </div>
  )
}

createRoot(document.getElementById('root')).render(<App />)
