import { definePreset } from '@primeuix/themes'
import Aura from '@primeuix/themes/aura'

export const FingerLabPreset = definePreset(Aura, {
  semantic: {
    primary: {
      50: '#f0fdfa',
      100: '#ccfbf1',
      200: '#99f6e4',
      300: '#5eead4',
      400: '#2dd4bf',
      500: '#14b8a6',
      600: '#0d9488',
      700: '#0f766e',
      800: '#115e59',
      900: '#134e4a',
      950: '#042f2e'
    },
    colorScheme: {
      light: {
        primary: {
          color: '#0f766e',
          contrastColor: '#ffffff',
          hoverColor: '#0d655e',
          activeColor: '#115e59'
        },
        surface: {
          0: '#ffffff',
          50: '#f8f9fb',
          100: '#f1f3f6',
          200: '#e4e7ec',
          300: '#d0d5dd',
          400: '#98a2b3',
          500: '#667085',
          600: '#475467',
          700: '#344054',
          800: '#1d2939',
          900: '#111827',
          950: '#0a0e17'
        }
      },
      dark: {
        primary: {
          color: '#14b8a6',
          contrastColor: '#042f2e',
          hoverColor: '#2dd4bf',
          activeColor: '#0d9488'
        },
        highlight: {
          background: 'rgba(45, 212, 191, 0.14)',
          focusBackground: 'rgba(45, 212, 191, 0.22)',
          color: '#5eead4',
          focusColor: '#99f6e4'
        },
        surface: {
          0: '#ffffff',
          50: '#f8fafc',
          100: '#f1f5f9',
          200: '#e2e8f0',
          300: '#cbd5e1',
          400: '#94a3b8',
          500: '#64748b',
          600: '#475569',
          700: '#263042',
          800: '#181e29',
          900: '#12161f',
          950: '#0b0e13'
        }
      }
    }
  }
})
