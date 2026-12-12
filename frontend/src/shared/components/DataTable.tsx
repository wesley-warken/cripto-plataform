import {
  flexRender,
  getCoreRowModel,
  getSortedRowModel,
  useReactTable,
  type ColumnDef,
  type OnChangeFn,
  type SortingState,
} from '@tanstack/react-table';
import { ArrowDown, ArrowUp, ArrowUpDown, ChevronLeft, ChevronRight } from 'lucide-react';
import { useState, type ReactNode } from 'react';
import type { ProblemDetail } from '@/shared/api/types';
import { ProblemDetailAlert } from '@/shared/components/ProblemDetailAlert';
import { cn } from '@/shared/utils/cn';

export interface DataTablePagination {
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  onPageChange: (nextPage: number) => void;
}

export interface DataTableProps<TData extends { id: string }> {
  data: TData[];
  columns: ColumnDef<TData, unknown>[];
  loading?: boolean;
  error?: ProblemDetail | null;
  emptyState?: ReactNode;
  caption?: string;
  sorting?: SortingState;
  onSortingChange?: OnChangeFn<SortingState>;
  manualSorting?: boolean;
  pagination?: DataTablePagination;
  onRowClick?: (row: TData) => void;
  stickyFirstColumn?: boolean;
  skeletonRows?: number;
  className?: string;
}

export function DataTable<TData extends { id: string }>({
  data,
  columns,
  loading = false,
  error = null,
  emptyState,
  caption,
  sorting: controlledSorting,
  onSortingChange: controlledOnSortingChange,
  manualSorting = false,
  pagination,
  onRowClick,
  stickyFirstColumn = true,
  skeletonRows = 6,
  className,
}: DataTableProps<TData>) {
  const [internalSorting, setInternalSorting] = useState<SortingState>([]);
  const sorting = controlledSorting ?? internalSorting;
  const onSortingChange = controlledOnSortingChange ?? setInternalSorting;

  const table = useReactTable({
    data,
    columns,
    state: { sorting },
    onSortingChange,
    manualSorting,
    getRowId: (row) => row.id,
    getCoreRowModel: getCoreRowModel(),
    getSortedRowModel: manualSorting ? undefined : getSortedRowModel(),
  });

  if (error) {
    return <ProblemDetailAlert problem={error} className={className} />;
  }

  return (
    <div className={cn('panel-surface overflow-hidden', className)}>
      <div className="w-full overflow-x-auto">
        <table className="w-full border-collapse text-left text-[14px]">
          {caption ? <caption className="sr-only">{caption}</caption> : null}
          <thead className="border-b border-line bg-surface">
            {table.getHeaderGroups().map((headerGroup) => (
              <tr key={headerGroup.id}>
                {headerGroup.headers.map((header, idx) => {
                  const canSort = header.column.getCanSort();
                  const sorted = header.column.getIsSorted();
                  const isNumeric = Boolean(
                    (header.column.columnDef.meta as { numeric?: boolean } | undefined)?.numeric,
                  );

                  return (
                    <th
                      key={header.id}
                      scope="col"
                      aria-sort={
                        sorted === 'asc'
                          ? 'ascending'
                          : sorted === 'desc'
                            ? 'descending'
                            : 'none'
                      }
                      className={cn(
                        'whitespace-nowrap px-4 py-3 text-[13px] font-medium text-muted',
                        isNumeric && 'text-right',
                        stickyFirstColumn &&
                          idx === 0 &&
                          'sticky left-0 z-10 bg-surface border-r border-line md:border-r-0',
                      )}
                    >
                      {header.isPlaceholder ? null : canSort ? (
                        <button
                          type="button"
                          onClick={header.column.getToggleSortingHandler()}
                          className={cn(
                            'inline-flex min-h-[32px] items-center gap-1.5 rounded-[var(--radius-control)] text-[13px] font-medium text-muted transition-colors hover:text-ink',
                            isNumeric && 'ml-auto flex-row-reverse',
                          )}
                        >
                          <span>
                            {flexRender(header.column.columnDef.header, header.getContext())}
                          </span>
                          <span className="t-icon-swap inline-flex h-4 w-4 items-center justify-center">
                            {sorted === 'asc' ? (
                              <ArrowUp
                                className="t-icon h-3.5 w-3.5 text-action-strong"
                                strokeWidth={1.5}
                                aria-hidden="true"
                              />
                            ) : sorted === 'desc' ? (
                              <ArrowDown
                                className="t-icon h-3.5 w-3.5 text-action-strong"
                                strokeWidth={1.5}
                                aria-hidden="true"
                              />
                            ) : (
                              <ArrowUpDown
                                className="t-icon h-3.5 w-3.5 opacity-60"
                                strokeWidth={1.5}
                                aria-hidden="true"
                              />
                            )}
                          </span>
                        </button>
                      ) : (
                        flexRender(header.column.columnDef.header, header.getContext())
                      )}
                    </th>
                  );
                })}
              </tr>
            ))}
          </thead>

          <tbody className="divide-y divide-line">
            {loading ? (
              Array.from({ length: skeletonRows }).map((_, rowIdx) => (
                <tr key={`skeleton-row-${rowIdx}`} className="t-skel h-[44px]" aria-busy="true">
                  {columns.map((_, colIdx) => (
                    <td key={`skeleton-cell-${rowIdx}-${colIdx}`} className="px-4 py-2.5">
                      <div className="t-skel-skeleton h-4 w-full max-w-[140px] rounded-[var(--radius-control)] bg-elevated" />
                    </td>
                  ))}
                </tr>
              ))
            ) : table.getRowModel().rows.length === 0 ? (
              <tr>
                <td colSpan={columns.length} className="px-6 py-10 text-center text-[14px] text-muted">
                  {emptyState ?? 'Nenhum registro encontrado para os filtros aplicados.'}
                </td>
              </tr>
            ) : (
              table.getRowModel().rows.map((row) => (
                <tr
                  key={row.id}
                  onClick={onRowClick ? () => onRowClick(row.original) : undefined}
                  className={cn(
                    'h-[44px] bg-surface transition-colors hover:bg-elevated',
                    onRowClick && 'cursor-pointer',
                  )}
                >
                  {row.getVisibleCells().map((cell, idx) => {
                    const isNumeric = Boolean(
                      (cell.column.columnDef.meta as { numeric?: boolean } | undefined)?.numeric,
                    );
                    return (
                      <td
                        key={cell.id}
                        className={cn(
                          'whitespace-nowrap px-4 py-2.5 text-[14px] text-ink',
                          isNumeric && 'tabular-nums-mono text-right',
                          stickyFirstColumn &&
                            idx === 0 &&
                            'sticky left-0 z-10 bg-inherit border-r border-line md:border-r-0',
                        )}
                      >
                        {flexRender(cell.column.columnDef.cell, cell.getContext())}
                      </td>
                    );
                  })}
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>

      {pagination && pagination.totalPages > 1 ? (
        <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line bg-surface px-4 py-3 text-[13px] text-muted">
          <span className="tabular-nums-mono">
            Página {pagination.page + 1} de {pagination.totalPages} · {pagination.totalElements}{' '}
            itens
          </span>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => pagination.onPageChange(Math.max(0, pagination.page - 1))}
              disabled={pagination.page <= 0}
              className="btn btn--secondary min-h-[36px] px-3"
              aria-label="Página anterior"
            >
              <ChevronLeft className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
              <span>Anterior</span>
            </button>
            <button
              type="button"
              onClick={() =>
                pagination.onPageChange(Math.min(pagination.totalPages - 1, pagination.page + 1))
              }
              disabled={pagination.page + 1 >= pagination.totalPages}
              className="btn btn--secondary min-h-[36px] px-3"
              aria-label="Próxima página"
            >
              <span>Próxima</span>
              <ChevronRight className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            </button>
          </div>
        </div>
      ) : null}
    </div>
  );
}
