export default {
  content: ['./index.html', './src/**/*.{js,jsx}'],
  important: '#root',
  corePlugins: { preflight: false },
  theme: {
    extend: {
      colors: {
        background: 'hsl(var(--dashboard-background))',
        foreground: 'hsl(var(--dashboard-foreground))',
        card: 'hsl(var(--dashboard-card))',
        border: 'hsl(var(--dashboard-border))',
        primary: { DEFAULT: 'hsl(var(--dashboard-primary))', foreground: '#ffffff' },
        muted: { DEFAULT: 'hsl(var(--dashboard-muted))', foreground: 'hsl(var(--dashboard-muted-foreground))' },
        accent: { DEFAULT: 'hsl(var(--dashboard-accent))', foreground: 'hsl(var(--dashboard-primary))' },
      },
      fontFamily: { sans: ['Inter Variable', 'Inter', 'Segoe UI', 'sans-serif'] },
    },
  },
  plugins: [],
};
