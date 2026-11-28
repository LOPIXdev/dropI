import { createRoot } from 'react-dom/client'
import './style.css'

const root = document.getElementById('root')

if (!root) {
  throw new Error('DropI root element is missing.')
}

createRoot(root).render(
  <main>
    <h1>DropI</h1>
    <p>Quick thought capture across devices.</p>
  </main>,
)
