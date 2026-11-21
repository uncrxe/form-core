import type { CapacitorConfig } from '@capacitor/cli';

const config: CapacitorConfig = {
  appId: 'com.formcore.app',
  appName: 'FORM',
  webDir: 'dist',
  backgroundColor: '#080D0E',
  android: {
    backgroundColor: '#080D0E',
  },
  plugins: {
    SystemBars: {
      hidden: true,
      style: 'DARK',
      insetsHandling: 'disable',
    },
  },
};

export default config;
