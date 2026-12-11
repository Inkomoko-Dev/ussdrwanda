import { useMemo, useState } from 'react';
import { api, qs } from '../api';
import {
  ColumnDef,
  ColumnPicker,
  ExportMenu,
  PrintButton,
  downloadExport,
  exportQuery,
  useColumnPrefs,
  visibleColumns,
  type ExportFormat,
} from '../components/DataTools';
import { Alert, Card, PageHead, Pager, fmtDate, useLoad } from '../components/ui';
import type { AuditLog, Page } from '../types';

export default function Audit() {
  const [actor, setActor] = useState('');
  const [page, setPage] = useState(0);
  const [exportError, setExportError] = useState('');
  const [exporting, setExporting] = useState(false);
  const { data, error } = useLoad(() => api.get<Page<AuditLog>>(`/api/admin/audit-logs${qs({ actor, page, size: 50 })}`), [actor, page]);

  const columnDefs: ColumnDef<AuditLog>[] = useMemo(() => [
    { id: 'loggedAt', label: 'When', render: (a) => fmtDate(a.loggedAt) },
    { id: 'actor', label: 'Actor', className: 'mono', render: (a) => a.actor },
    { id: 'channel', label: 'Channel', render: (a) => a.channel },
    { id: 'ipAddress', label: 'IP address', className: 'mono', render: (a) => a.ipAddress ?? '—' },
    { id: 'ipCountry', label: 'Country', render: (a) => a.ipCountry ?? '—' },
    { id: 'action', label: 'Action', className: 'mono', render: (a) => a.action },
    { id: 'resource', label: 'Resource', className: 'mono', render: (a) => a.resource ?? '' },
    {
      id: 'success',
      label: 'Result',
      render: (a) => (a.success ? <span className="badge ok">OK</span> : <span className="badge bad">Failed</span>),
    },
    { id: 'detail', label: 'Detail', render: (a) => a.detail ?? '' },
  ], []);

  const prefs = useColumnPrefs('portal.columns.audit', columnDefs);
  const shown = visibleColumns(columnDefs, prefs.visible);

  async function doExport(format: ExportFormat) {
    setExportError('');
    setExporting(true);
    try {
      await downloadExport(
        `/api/admin/audit-logs/export${exportQuery({ actor }, format, prefs.exportParam())}`,
        `audit-log.${format}`,
      );
    } catch (e) {
      setExportError((e as Error).message);
    } finally {
      setExporting(false);
    }
  }

  return (
    <>
      <PageHead title="Audit log" subtitle="Append-only record of USSD, portal and system actions" />
      <Alert>{error || exportError}</Alert>
      <Card>
        <div className="toolbar no-print">
          <input placeholder="Filter by actor (phone or username)" value={actor} onChange={(e) => { setActor(e.target.value); setPage(0); }} />
          <ColumnPicker columns={columnDefs} visible={prefs.visible} onToggle={prefs.toggle} onReset={prefs.reset} />
          <ExportMenu onExport={doExport} busy={exporting} />
          <PrintButton />
        </div>
        <div className="table-wrap printable-area">
          <table>
            <thead><tr>{shown.map((c) => <th key={c.id} className={c.className}>{c.label}</th>)}</tr></thead>
            <tbody>
              {data?.content.map((a) => (
                <tr key={a.id}>
                  {shown.map((col) => <td key={col.id} className={col.className}>{col.render(a)}</td>)}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <Pager page={data ?? undefined} onPage={setPage} />
      </Card>
    </>
  );
}
