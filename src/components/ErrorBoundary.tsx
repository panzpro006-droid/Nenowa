import React from 'react';

interface State {
  hasError: boolean;
  message: string;
}

export class ErrorBoundary extends React.Component<{ children: React.ReactNode }, State> {
  state: State = { hasError: false, message: '' };

  static getDerivedStateFromError(error: Error): State {
    return { hasError: true, message: error?.message || 'Unexpected error occurred.' };
  }

  componentDidCatch(error: Error) {
    console.error('NENOWA UI boundary caught error:', error);
  }

  render() {
    if (this.state.hasError) {
      return (
        <div className="min-h-screen flex items-center justify-center p-6 bg-[var(--nenowa-bg)] text-[var(--nenowa-text)]">
          <div className="max-w-md w-full nenowa-surface rounded-2xl p-6 space-y-4">
            <h1 className="text-xl font-bold">Something went wrong</h1>
            <p className="text-sm text-[var(--nenowa-dim)]">
              A section failed to render. You can reload to resume your session.
            </p>
            <button
              type="button"
              onClick={() => window.location.reload()}
              className="nenowa-btn px-5 py-2.5 rounded-full text-sm"
            >
              Reload NENOWA
            </button>
          </div>
        </div>
      );
    }
    return this.props.children;
  }
}
