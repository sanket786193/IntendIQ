import React, { useState } from 'react';
import { Table } from 'lucide-react';
import { Card } from '@/components/ui/Badges';

export function ChartContainer({
  title,
  subtitle,
  unit,
  isPending,
  error,
  empty,
  emptyMessage = 'No series data observed for the selected period.',
  tableColumns,
  tableRows,
  children,
}: {
  title: string;
  subtitle?: string;
  unit?: string;
  isPending?: boolean;
  error?: Error | null;
  empty?: boolean;
  emptyMessage?: string;
  tableColumns: string[];
  tableRows: Array<Array<string | number>>;
  children: React.ReactNode;
}) {
  const [showTable, setShowTable] = useState(false);

  return (
    <Card className="space-y-3">
      <div className="flex flex-wrap items-start justify-between gap-2">
        <div>
          <h2 className="text-sm font-semibold text-fg">{title}</h2>
          {(subtitle || unit) && (
            <p className="text-[11px] text-muted mt-0.5">
              {subtitle}
              {subtitle && unit ? ' • ' : ''}
              {unit ? `Units: ${unit}` : ''}
            </p>
          )}
        </div>
        {!isPending && !error && !empty && tableRows.length > 0 && (
          <button
            type="button"
            aria-expanded={showTable}
            onClick={() => setShowTable((v) => !v)}
            className="inline-flex items-center gap-1 rounded border border-border bg-elevated px-2 py-1 text-[11px] text-muted hover:text-fg"
          >
            <Table className="h-3 w-3" aria-hidden="true" />
            <span>{showTable ? 'View chart' : 'Data table'}</span>
          </button>
        )}
      </div>

      {isPending ? (
        <div className="h-56 flex items-center justify-center text-xs text-muted">Loading chart...</div>
      ) : error ? (
        <div role="alert" className="h-56 flex items-center justify-center text-xs text-red-400">
          {error.message}
        </div>
      ) : empty ? (
        <div className="h-56 flex items-center justify-center text-xs text-muted border border-dashed border-border rounded">
          {emptyMessage}
        </div>
      ) : showTable ? (
        <div className="max-h-56 overflow-auto rounded border border-border">
          <table className="w-full text-left text-xs tabular-nums">
            <thead className="border-b border-border bg-elevated text-muted">
              <tr>
                {tableColumns.map((col) => (
                  <th key={col} className="px-3 py-2 font-semibold">
                    {col}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {tableRows.map((row, idx) => (
                <tr key={idx}>
                  {row.map((val, cIdx) => (
                    <td key={cIdx} className="px-3 py-1.5">
                      {val}
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : (
        <div className="h-56">{children}</div>
      )}
    </Card>
  );
}
