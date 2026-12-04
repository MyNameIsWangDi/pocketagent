declare global {
  interface Window {
    pocket: any;
  }
}

export const api = () => window.pocket;

export function hasBridge(): boolean {
  return typeof window !== 'undefined' && !!window.pocket;
}
