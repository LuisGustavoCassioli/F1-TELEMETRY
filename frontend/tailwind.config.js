/** @type {import('tailwindcss').Config} */
export default {
  content: [
    "./index.html",
    "./src/**/*.{js,ts,jsx,tsx}",
  ],
  theme: {
    extend: {
      colors: {
        telemetry: {
          bg: '#0c0d10',
          panel: '#13151a',
          panelAlt: '#191c23',
          border: '#262a34',
          red: '#e10600',
          redDark: '#9e0400',
          text: '#f3f4f6',
          muted: '#8e95a5',
          emerald: '#10b981',
          amber: '#f59e0b'
        }
      },
      fontFamily: {
        sans: ['Inter', 'system-ui', '-apple-system', 'sans-serif'],
        mono: ['JetBrains Mono', 'Consolas', 'monospace'],
      }
    },
  },
  plugins: [],
}
