import { useEffect, useState } from 'react'

type Theme = 'light' | 'dark'
const key = 'frontline.theme'

function initialTheme(): Theme {
  try {
    const value = localStorage.getItem(key)
    if (value === 'light' || value === 'dark') return value
  } catch { /* Appearance still works without browser storage. */ }
  return matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light'
}

export function useTheme() {
  const [theme, setTheme] = useState<Theme>(initialTheme)
  useEffect(() => {
    document.documentElement.classList.toggle('dark', theme === 'dark')
    document.documentElement.style.colorScheme = theme
    try { localStorage.setItem(key, theme) } catch { /* Keep the in-memory preference. */ }
  }, [theme])
  return { theme, toggle: () => setTheme((value) => value === 'dark' ? 'light' : 'dark') }
}
