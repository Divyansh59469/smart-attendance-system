import { useState } from 'react'
import { api } from './api'
import { Form, Table, thisMonth, time, useLoad } from './ui'

const Err = ({ text }) => text ? <p className="error">{text}</p> : null
const Month = ({ value, set }) => <input type="month" aria-label="Month" value={value} onChange={(e) => set(e.target.value)} />

export function Attendance({ role }) {
  const [month, setMonth] = useState(thisMonth())
  const admin = role === 'ADMIN'
  const [mine, mineError, reload] = useLoad(admin ? null : `/api/attendance/me?month=${month}`)
  const [report, reportError] = useLoad(role === 'EMPLOYEE' ? null : `/api/attendance/report?month=${month}`)
  const [message, setMessage] = useState('')
  const scan = async () => {
    try {
      const r = await api('/api/attendance/scan', 'POST')
      setMessage(r.checkOut ? `Checked out at ${time(r.checkOut)}` : `Checked in at ${time(r.checkIn)}`)
      reload()
    } catch (e) { setMessage(e.message) }
  }
  return (<>
    <h2>Attendance</h2>
    {!admin && <><button className="scan" onClick={scan}>Scan fingerprint</button><p>Simulated: no biometric data is read. {message}</p></>}
    <div className="row"><Month value={month} set={setMonth} /></div>
    {!admin && <><Err text={mineError} /><Table head={['Date', 'Check in', 'Check out']}
      rows={(mine || []).map((a) => [a.date, time(a.checkIn), time(a.checkOut)])} /></>}
    {role !== 'EMPLOYEE' && <><h3>Team report</h3><Err text={reportError} /><Table head={['ID', 'Name', 'Department', 'Days present']}
      rows={(report || []).map((s) => [s.employeeCode, s.name, s.department, s.daysPresent])} /></>}
  </>)
}

export function Leave({ role }) {
  const admin = role === 'ADMIN'
  const decider = role !== 'EMPLOYEE'
  const [mine, mineError, reloadMine] = useLoad(admin ? null : '/api/leaves/me')
  const [pending, pendingError, reloadPending] = useLoad(decider ? '/api/leaves/pending' : null)
  const [error, setError] = useState('')
  const decide = (id, action) => api(`/api/leaves/${id}/${action}`, 'POST').then(reloadPending).catch((e) => setError(e.message))
  return (<>
    <h2>Leave</h2>
    {!admin && <>
      <Form button="Apply for leave" fields={[{ name: 'fromDate', label: 'From', type: 'date' }, { name: 'toDate', label: 'To', type: 'date' }, { name: 'reason', label: 'Reason', maxLength: 500 }]}
        onSubmit={async (v) => { await api('/api/leaves', 'POST', v); reloadMine() }} />
      <Err text={mineError} />
      <Table head={['From', 'To', 'Reason', 'Status']} rows={(mine || []).map((l) => [l.fromDate, l.toDate, l.reason, l.status])} />
    </>}
    {decider && <><h3>Waiting for approval</h3><Err text={pendingError || error} />
      <Table head={['Name', 'From', 'To', 'Reason', '']} rows={(pending || []).map((l) => [l.name, l.fromDate, l.toDate, l.reason,
        <><button onClick={() => decide(l.id, 'approve')}>Approve</button> <button onClick={() => decide(l.id, 'reject')}>Reject</button></>])} /></>}
  </>)
}

export function Employees({ role }) {
  const [q, setQ] = useState('')
  const [active, setActive] = useState(true)
  const [page, setPage] = useState(0)
  const [data, loadError, reload] = useLoad(`/api/employees?q=${encodeURIComponent(q)}&active=${active}&page=${page}&size=10`)
  const [departments, , reloadDepartments] = useLoad('/api/departments')
  const [editing, setEditing] = useState(null)
  const [error, setError] = useState('')
  const options = (departments || []).map((d) => [d.id, d.name])
  const roles = (role === 'ADMIN' ? ['EMPLOYEE', 'MANAGER', 'HR', 'ADMIN'] : ['EMPLOYEE', 'MANAGER']).map((r) => [r, r])
  const toggle = (e) => api(`/api/employees/${e.id}${e.active ? '' : '/restore'}`, e.active ? 'DELETE' : 'POST')
    .then(reload).catch((x) => setError(x.message))
  return (<>
    <h2>Departments</h2>
    <p>{options.map((o) => o[1]).join(', ') || 'Add a department first.'}</p>
    <Form button="Add department" fields={[{ name: 'name', label: 'Department name' }]}
      onSubmit={async (v) => { await api('/api/departments', 'POST', v); reloadDepartments() }} />
    <h2>Add employee</h2>
    <Form button="Add employee" fields={[
      { name: 'employeeCode', label: 'Employee ID' }, { name: 'name', label: 'Name' }, { name: 'email', label: 'Email', type: 'email' },
      { name: 'departmentId', label: 'Department', options }, { name: 'salary', label: 'Monthly salary', type: 'number', min: 1 },
      { name: 'username', label: 'Username', autoComplete: 'off' }, { name: 'password', label: 'Password (8+)', type: 'password', minLength: 8, autoComplete: 'new-password' },
      { name: 'role', label: 'Role', options: roles }]}
      onSubmit={async (v) => { await api('/api/employees', 'POST', v); reload() }} />
    <h2>Employees</h2>
    <div className="row">
      <input placeholder="Search name or ID" value={q} onChange={(e) => { setQ(e.target.value); setPage(0) }} />
      <button onClick={() => { setActive(!active); setPage(0) }}>{active ? 'Show deactivated' : 'Show active'}</button>
    </div>
    <Err text={loadError || error} />
    {editing && <div key={editing.id}><p>Editing {editing.employeeCode}</p>
      <Form button="Save changes" fields={[{ name: 'name', label: 'Name', defaultValue: editing.name },
        { name: 'email', label: 'Email', type: 'email', defaultValue: editing.email }, { name: 'departmentId', label: 'Department', options }]}
        onSubmit={async (v) => { await api(`/api/employees/${editing.id}`, 'PUT', v); setEditing(null); reload() }} /></div>}
    <Table head={['ID', 'Name', 'Email', 'Department', 'Salary', '']} rows={(data?.items || []).map((e) => [e.employeeCode, e.name, e.email, e.department, e.salary,
      <><button onClick={() => setEditing(e)}>Edit</button> <button onClick={() => toggle(e)}>{e.active ? 'Deactivate' : 'Restore'}</button></>])} />
    <div className="row">
      {page > 0 && <button onClick={() => setPage(page - 1)}>Previous</button>}
      {data && page + 1 < data.totalPages && <button onClick={() => setPage(page + 1)}>Next</button>}
    </div>
  </>)
}

export function Payroll({ role }) {
  const [month, setMonth] = useState(thisMonth())
  const manage = role === 'ADMIN' || role === 'HR'
  const [data, error, reload] = useLoad(`/api/payroll/${manage ? 'report' : 'me'}?month=${month}`)
  const [departments] = useLoad(manage ? '/api/departments' : null)
  const [message, setMessage] = useState('')
  const rows = data ? [data].flat() : []
  return (<>
    <h2>Payroll</h2>
    <div className="row"><Month value={month} set={setMonth} /></div>
    <Err text={error} />
    <Table head={['ID', 'Name', 'Salary', 'Working days', 'Absent', 'Deduction', 'Net pay']}
      rows={rows.map((p) => [p.employeeCode, p.name, p.salary, p.workingDays, p.absentDays, p.deduction, p.netPay])} />
    {manage && <><h3>Bulk salary increase</h3>
      <Form button="Raise salaries" fields={[{ name: 'departmentId', label: 'Department', options: [['all', 'Everyone'], ...(departments || []).map((d) => [d.id, d.name])] },
        { name: 'percent', label: 'Percent', type: 'number', min: 0.01, max: 100, step: 0.01 }]}
        onSubmit={async ({ departmentId, percent }) => {
          const r = await api('/api/payroll/increment', 'POST', { departmentId: departmentId === 'all' ? null : departmentId, percent })
          setMessage(`Updated ${r.updated} employees`); reload()
        }} />
      <p>{message}</p></>}
  </>)
}

export function Audit() {
  const [logs, error] = useLoad('/api/audit-logs')
  return (<><h2>Audit logs</h2><Err text={error} />
    <Table head={['When', 'Who', 'Action', 'Details']} rows={(logs || []).map((l) => [new Date(l.createdAt).toLocaleString('en-IN'), l.actor, l.action, l.details])} /></>)
}
