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
      500: '#0f766e',
      600: '#0d655e',
      700: '#115e59',
      800: '#134e4a',
      900: '#0f3d3a',
      950: '#042f2e'
    },
    colorScheme: {
      light: {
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
        surface: {
          0: '#ffffff',
          50: '#f8fafc',
          100: '#f1f5f9',
          200: '#e2e8f0',
          300: '#cbd5e1',
          400: '#94a3b8',
          500: '#64748b',
          600: '#475569',
          700: '#2b3340',
          800: '#1d222b',
          900: '#161a20',
          950: '#0f1216'
        }
      }
    }
  }
})
