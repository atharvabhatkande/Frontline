import { createContext, useContext, type ReactNode } from 'react'
import { Moon, Sun } from 'lucide-react'
import { Toaster } from 'sonner'
import { useTheme } from '@/hooks/use-theme'
import { Button } from '@/components/ui/button'

const ThemeContext = createContext<ReturnType<typeof useTheme> | null>(null)

export function ThemeProvider({ children }: { children: ReactNode }) {
  const appearance = useTheme()
  return <ThemeContext.Provider value={appearance}>
    {children}
    <Toaster theme={appearance.theme} position="bottom-right" richColors closeButton />
  </ThemeContext.Provider>
}

export function useAppearance() {
  const appearance = useContext(ThemeContext)
  if (!appearance) throw new Error('ThemeProvider is required')
  return appearance
}

export function ThemeToggle() {
  const { theme, toggle } = useAppearance()
  const label = theme === 'dark' ? 'Switch to light mode' : 'Switch to dark mode'
  return <Button type="button" variant="ghost" size="icon" aria-label={label} title={label} onClick={toggle}>
    {theme === 'dark' ? <Sun /> : <Moon />}
  </Button>
}
