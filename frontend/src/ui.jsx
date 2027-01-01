import { useCallback, useEffect, useState } from 'react'
import { api } from './api'

export const thisMonth = () => new Date().toLocaleDateString('en-CA').slice(0, 7)
export const time = (v) => (v ? new Date(v).toLocaleTimeString('en-IN') : '-')

export function useLoad(path) {
  const [data, setData] = useState(null)
  const [error, setError] = useState('')
  const load = useCallback(() => {
    if (!path) return
    setError('')
    api(path).then(setData).catch((e) => { setData(null); setError(e.message) })
  }, [path])
  useEffect(load, [load])
  return [data, error, load]
}

export function Table({ head, rows }) {
  if (!rows.length) return <p>Nothing to show yet.</p>
  return (
    <div className="wrap"><table>
      <thead><tr>{head.map((h) => <th key={h}>{h}</th>)}</tr></thead>
      <tbody>{rows.map((r, i) => <tr key={i}>{r.map((c, j) => <td key={j}>{c}</td>)}</tr>)}</tbody>
    </table></div>
  )
}

export function Form({ fields, button, onSubmit }) {
  const [error, setError] = useState('')
  const submit = async (e) => {
    e.preventDefault()
    const form = e.target
    try {
      setError('')
      await onSubmit(Object.fromEntries(new FormData(form)))
      form.reset()
    } catch (err) { setError(err.message) }
  }
  return (
    <form onSubmit={submit}>
      <div className="row">
        {fields.map(({ name, label, options, ...rest }) => options ? (
          <select key={name} name={name} required aria-label={label}>
            <option value="">{label}</option>
            {options.map(([v, t]) => <option key={v} value={v}>{t}</option>)}
          </select>
        ) : (
          <input key={name} name={name} placeholder={label} aria-label={label} required {...rest} />
        ))}
        <button>{button}</button>
      </div>
      {error && <p className="error">{error}</p>}
    </form>
  )
}
