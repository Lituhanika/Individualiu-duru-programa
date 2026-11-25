import { buildDxf, encodeDxf, type Catalog, type DoorConfig } from '@duru/shared';

/** Brėžinio eksportas DXF formatu (FR13): failas atsisiunčiamas naršyklėje. */
export function exportDxf(catalog: Catalog, config: DoorConfig, projectName: string): void {
  const dxf = buildDxf(catalog, config);
  if (!dxf) return;
  const bytes = encodeDxf(dxf);
  const url = URL.createObjectURL(new Blob([bytes.slice().buffer], { type: 'application/dxf' }));
  const a = document.createElement('a');
  a.href = url;
  a.download = `${(projectName || 'durys').replace(/[^\p{L}\p{N}_-]+/gu, '_')}.dxf`;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
