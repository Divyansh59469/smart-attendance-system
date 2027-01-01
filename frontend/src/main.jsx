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
      <h1>Smart Attendance</h1>
      <Form button="Log in" fields={[{ name: 'username', label: 'Username' }, { name: 'password', label: 'Password', type: 'password' }]}
        onSubmit={async (v) => {
          const r = await api('/api/auth/login', 'POST', v)
          sessionStorage.setItem('token', r.token)
          sessionStorage.setItem('role', r.role)
          setRole(r.role)
        }} />
    </div>
  )
  const tabs = Object.keys(pages).filter((t) =>
    t === 'Employees' ? ['ADMIN', 'HR'].includes(role) : t === 'Audit logs' ? role === 'ADMIN' : true)
  const Page = pages[tab]
  return (<>
    <header>
      <strong>Smart Attendance ({role})</strong>
      {tabs.map((t) => <button key={t} className={t === tab ? 'on' : ''} onClick={() => setTab(t)}>{t}</button>)}
      <button onClick={() => { sessionStorage.clear(); location.reload() }}>Log out</button>
    </header>
    <main><Page role={role} /></main>
  </>)
}

createRoot(document.getElementById('root')).render(<App />)
