import { createTheme } from '@mui/material/styles'

export const theme = createTheme({
  palette: {
    primary: { main: '#1f4d3a', light: '#4c7a64', dark: '#12352a' },
    secondary: { main: '#8a5a12' },
    warning: { main: '#b45309' },
    error: { main: '#b3261e' },
    success: { main: '#2e7d4f' },
    background: { default: '#f3f5f0', paper: '#ffffff' },
    text: { primary: '#1b241f', secondary: '#55615a' },
  },
  shape: { borderRadius: 10 },
  typography: {
    fontFamily: 'system-ui, -apple-system, "Segoe UI", Roboto, "Noto Sans", sans-serif',
    h4: { fontWeight: 700, fontSize: '1.7rem' },
    h5: { fontWeight: 700, fontSize: '1.3rem' },
    h6: { fontWeight: 650, fontSize: '1.05rem' },
    button: { textTransform: 'none', fontWeight: 600 },
  },
  components: {
    MuiCard: { defaultProps: { variant: 'outlined' } },
    MuiButton: { defaultProps: { disableElevation: true } },
    MuiTextField: { defaultProps: { size: 'small', fullWidth: true } },
  },
})
