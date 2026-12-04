import React from 'react';

interface Props { children: React.ReactNode }
interface State { error: Error | null; info?: string }

export class ErrorBoundary extends React.Component<Props, State> {
  state: State = { error: null };

  static getDerivedStateFromError(error: Error) {
    return { error };
  }

  componentDidCatch(error: Error, info: React.ErrorInfo) {
    console.error('[boundary]', error, info.componentStack);
    this.setState({ error, info: info.componentStack || '' });
  }

  render() {
    if (this.state.error) {
      return (
        <div className="page">
          <div className="page-inner">
            <div className="page-title">页面出错了</div>
            <div className="page-desc">{this.state.error.message}</div>
            <div className="panel" style={{ marginTop: 12 }}>
              <pre style={{ fontFamily: 'var(--mono)', fontSize: 11.5, whiteSpace: 'pre-wrap', color: 'var(--text-2)' }}>
                {String((this.state.error as any).stack || '').slice(0, 1600)}
              </pre>
              <button className="btn primary" style={{ marginTop: 12 }} onClick={() => this.setState({ error: null })}>
                重试
              </button>
            </div>
          </div>
        </div>
      );
    }
    return this.props.children;
  }
}
