import React from 'react';

interface ErrorBoundaryState {
  hasError: boolean;
  message: string;
}

export class ErrorBoundary extends React.Component<
  { children: React.ReactNode },
  ErrorBoundaryState
> {
  constructor(props: { children: React.ReactNode }) {
    super(props);
    this.state = { hasError: false, message: '' };
  }

  static getDerivedStateFromError(error: Error): ErrorBoundaryState {
    return { hasError: true, message: error?.message || 'Unexpected rendering error' };
  }

  override render() {
    if (this.state.hasError) {
      return (
        <div
          role="alert"
          className="m-6 rounded-lg border border-red-500/40 bg-red-500/10 p-6 text-sm text-fg"
        >
          <h2 className="text-base font-semibold text-red-400">Unable to render this view</h2>
          <p className="mt-1 text-muted">{this.state.message}</p>
          <div className="mt-4 flex gap-3">
            <button
              type="button"
              onClick={() => this.setState({ hasError: false, message: '' })}
              className="rounded-md bg-accent px-3 py-1.5 text-xs font-medium text-white"
            >
              Try again
            </button>
            <button
              type="button"
              onClick={() => window.location.reload()}
              className="rounded-md border border-border bg-elevated px-3 py-1.5 text-xs font-medium text-fg"
            >
              Reload application
            </button>
          </div>
        </div>
      );
    }
    return this.props.children;
  }
}
