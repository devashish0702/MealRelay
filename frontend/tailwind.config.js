/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,jsx}'],
  theme: {
    extend: {
      fontFamily: {
        sans: ['"Plus Jakarta Sans"', 'Inter', 'system-ui', '-apple-system', 'sans-serif'],
      },
      colors: {
        canvas: 'var(--bg-app)',
        surface: 'var(--bg-surface)',
        subtle: 'var(--bg-subtle)',
        line: 'var(--border-subtle)',
        'line-strong': 'var(--border-strong)',
        ink: {
          DEFAULT: 'var(--text-primary)',
          secondary: 'var(--text-secondary)',
          muted: 'var(--text-muted)',
        },
        limebrand: {
          DEFAULT: 'var(--accent-lime)',
          deep: 'var(--accent-lime-deep)',
          soft: 'var(--accent-lime-soft)',
        },
        amberbrand: {
          DEFAULT: 'var(--accent-amber)',
          soft: 'var(--accent-amber-soft)',
        },
        bluebrand: {
          DEFAULT: 'var(--accent-blue)',
          soft: 'var(--accent-blue-soft)',
        },
        dangerbrand: {
          DEFAULT: 'var(--accent-danger)',
          soft: 'var(--accent-danger-soft)',
        },
      },
      boxShadow: {
        card: 'var(--shadow-card)',
        float: 'var(--shadow-float)',
      },
      borderRadius: {
        '2xl': '16px',
        '3xl': '24px',
      },
    },
  },
  plugins: [],
};
