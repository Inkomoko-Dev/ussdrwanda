import { useEffect, useMemo, useState, type ReactNode } from 'react';
import { Columns3, Download, Printer } from 'lucide-react';
import { getToken, qs } from '../api';

export type ColumnDef<T> = {
  id: string;
  label: string;
  /** Shown by default (default true). */
  defaultVisible?: boolean;
  /** Included in exports (default true). Actions columns should set false. */
  exportable?: boolean;
  className?: string;
  render: (row: T) => ReactNode;
};

export function useColumnPrefs(
  storageKey: string,
  columns: { id: string; defaultVisible?: boolean; exportable?: boolean }[],
) {
  const defaults = useMemo(
    () => columns.filter((c) => c.defaultVisible !== false).map((c) => c.id),
    [columns],
  );
  const [visible, setVisible] = useState<string[]>(() => readPrefs(storageKey, defaults));

  useEffect(() => {
    const allowed = new Set(columns.map((c) => c.id));
    setVisible((prev) => {
      const next = prev.filter((id) => allowed.has(id));
      return next.length ? next : defaults;
    });
  }, [columns, defaults]);

  useEffect(() => {
    try {
      localStorage.setItem(storageKey, JSON.stringify(visible));
    } catch {
      /* ignore */
    }
  }, [storageKey, visible]);

  const toggle = (id: string) => {
    setVisible((prev) => {
      if (prev.includes(id)) {
        if (prev.length <= 1) return prev;
        return prev.filter((x) => x !== id);
      }
      const order = columns.map((c) => c.id);
      const next = [...prev, id];
      next.sort((a, b) => order.indexOf(a) - order.indexOf(b));
      return next;
    });
  };

  const reset = () => setVisible(defaults);
  const isVisible = (id: string) => visible.includes(id);
  const exportParam = () => visible
    .filter((id) => columns.find((c) => c.id === id)?.exportable !== false)
    .join(',');

  return { visible, toggle, reset, isVisible, exportParam };
}

function readPrefs(key: string, defaults: string[]): string[] {
  try {
    const raw = localStorage.getItem(key);
    if (!raw) return defaults;
    const parsed = JSON.parse(raw);
    if (!Array.isArray(parsed) || parsed.length === 0) return defaults;
    return parsed.filter((x): x is string => typeof x === 'string');
  } catch {
    return defaults;
  }
}

export function ColumnPicker({
  columns,
  visible,
  onToggle,
  onReset,
}: {
  columns: { id: string; label: string }[];
  visible: string[];
  onToggle: (id: string) => void;
  onReset: () => void;
}) {
  const [open, setOpen] = useState(false);
  return (
    <div className="data-tools-menu">
      <button type="button" className="btn secondary small" onClick={() => setOpen((o) => !o)}>
        <Columns3 size={15} /> Columns
      </button>
      {open && (
        <>
          <button type="button" className="data-tools-backdrop" aria-label="Close" onClick={() => setOpen(false)} />
          <div className="data-tools-popover">
            <div className="data-tools-popover-head">
              <strong>Visible columns</strong>
              <button type="button" className="btn ghost small" onClick={onReset}>Reset</button>
            </div>
            <ul className="data-tools-cols">
              {columns.map((c) => (
                <li key={c.id}>
                  <label className="check">
                    <input
                      type="checkbox"
                      checked={visible.includes(c.id)}
                      onChange={() => onToggle(c.id)}
                      disabled={visible.includes(c.id) && visible.length === 1}
                    />
                    {c.label}
                  </label>
                </li>
              ))}
            </ul>
          </div>
        </>
      )}
    </div>
  );
}

export type ExportFormat = 'csv' | 'xlsx' | 'pdf';

export function ExportMenu({
  onExport,
  busy,
}: {
  onExport: (format: ExportFormat) => void | Promise<void>;
  busy?: boolean;
}) {
  const [open, setOpen] = useState(false);
  const run = async (format: ExportFormat) => {
    setOpen(false);
    await onExport(format);
  };
  return (
    <div className="data-tools-menu">
      <button type="button" className="btn secondary small" disabled={busy} onClick={() => setOpen((o) => !o)}>
        <Download size={15} /> {busy ? 'Exporting…' : 'Export'}
      </button>
      {open && (
        <>
          <button type="button" className="data-tools-backdrop" aria-label="Close" onClick={() => setOpen(false)} />
          <div className="data-tools-popover data-tools-popover-sm">
            <button type="button" className="data-tools-action" onClick={() => run('csv')}>CSV</button>
            <button type="button" className="data-tools-action" onClick={() => run('xlsx')}>Excel (XLSX)</button>
            <button type="button" className="data-tools-action" onClick={() => run('pdf')}>PDF</button>
          </div>
        </>
      )}
    </div>
  );
}

export function PrintButton({ targetSelector = '.printable-area' }: { targetSelector?: string }) {
  return (
    <button
      type="button"
      className="btn secondary small no-print"
      onClick={() => {
        const el = document.querySelector(targetSelector);
        if (el) el.classList.add('print-focus');
        window.print();
        if (el) el.classList.remove('print-focus');
      }}
    >
      <Printer size={15} /> Print
    </button>
  );
}

export async function downloadExport(path: string, fallbackName: string) {
  const res = await fetch(path, {
    headers: getToken() ? { Authorization: `Bearer ${getToken()}` } : {},
  });
  if (!res.ok) {
    let message = `Export failed (${res.status})`;
    try {
      const body = await res.json();
      if (body?.message) message = body.message;
    } catch {
      /* ignore */
    }
    throw new Error(message);
  }
  const blob = await res.blob();
  const disposition = res.headers.get('Content-Disposition') ?? '';
  const match = /filename="?([^"]+)"?/i.exec(disposition);
  const name = match?.[1] ?? fallbackName;
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement('a');
  anchor.href = url;
  anchor.download = name;
  document.body.appendChild(anchor);
  anchor.click();
  anchor.remove();
  URL.revokeObjectURL(url);
}

export function exportQuery(params: Record<string, string | number | undefined | null>, format: ExportFormat, columns: string) {
  return qs({ ...params, format, columns });
}

export function visibleColumns<T>(defs: ColumnDef<T>[], visibleIds: string[]): ColumnDef<T>[] {
  const set = new Set(visibleIds);
  return defs.filter((c) => set.has(c.id));
}
