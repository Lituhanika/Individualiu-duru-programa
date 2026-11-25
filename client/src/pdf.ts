import { createElement } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import pdfMake from 'pdfmake/build/pdfmake';
import * as pdfFonts from 'pdfmake/build/vfs_fonts';
import type { TDocumentDefinitions } from 'pdfmake/interfaces';
import type { Catalog, DoorConfig, PriceBreakdown } from '@duru/shared';
import { findFrameInterval, findHeight, findSize } from '@duru/shared';
import { DoorDrawing } from './components/DoorDrawing';
import { HINGE_LABEL, SWING_LABEL, money } from './format';

// vfs_fonts eksportuoja šriftus skirtingai priklausomai nuo pdfmake versijos.
const fonts = pdfFonts as unknown as { vfs?: Record<string, string>; pdfMake?: { vfs: Record<string, string> }; default?: { vfs?: Record<string, string>; pdfMake?: { vfs: Record<string, string> } } };
(pdfMake as unknown as { vfs: Record<string, string> }).vfs =
  fonts.pdfMake?.vfs ?? fonts.vfs ?? fonts.default?.pdfMake?.vfs ?? fonts.default?.vfs ?? {};

/** Brėžinio ir sąmatos eksportas į PDF (FR10). */
export function exportPdf(args: { catalog: Catalog; config: DoorConfig; price: PriceBreakdown; projectName: string; clientName: string }): void {
  const { catalog: c, config, price, projectName, clientName } = args;
  const svg = renderToStaticMarkup(createElement(DoorDrawing, { catalog: c, config, pixelWidth: 330 }));
  const model = c.models.find((m) => m.id === config.modelId);
  const finish = c.finishes.find((f) => f.id === config.finishId);
  const size = findSize(c, config.sizeCode);
  const height = findHeight(c, config.heightCode);
  const interval = findFrameInterval(c, config.wallThicknessMm);
  const handle = c.handles.find((h) => h.id === config.handleId);
  const options = c.options.filter((o) => config.optionIds.includes(o.id)).map((o) => o.name);

  const params: [string, string][] = [
    ['Modelis', `${model?.name ?? ''}, apdaila ${finish?.name ?? ''}`],
    ['Varčia', `„${config.sizeCode}“ × „${config.heightCode}“ (${size?.leafWidthMm ?? '?'} × ${height?.leafHeightMm ?? '?'} mm)`],
    ['Sienos storis', `${config.wallThicknessMm} mm, staktos intervalas ${interval?.label ?? '—'}`],
    ['Anga', config.openingWidthMm != null && config.openingHeightMm != null ? `${config.openingWidthMm} × ${config.openingHeightMm} mm` : 'nenurodyta'],
    ['Vyriai / varstymas', `${HINGE_LABEL[config.hingeSide]}, ${SWING_LABEL[config.swing].toLowerCase()}`],
    ['Rankena', handle?.name ?? ''],
    ['Parinktys', options.length ? options.join(', ') : 'nėra'],
  ];

  const priceBody = price.individual
    ? [[{ text: 'Kaina pateikiama individualiai.', colSpan: 2 }, '']]
    : [
        ...price.lines.map((l) => [l.label, { text: money(l.amount), alignment: 'right' }]),
        ['Iš viso be PVM', { text: money(price.net), alignment: 'right' }],
        ['PVM', { text: money(price.vat), alignment: 'right' }],
        [{ text: 'Iš viso su PVM', bold: true }, { text: money(price.gross), alignment: 'right', bold: true }],
      ];

  const doc: TDocumentDefinitions = {
    pageSize: 'A4',
    pageMargins: [40, 40, 40, 40],
    defaultStyle: { fontSize: 10 },
    content: [
      { text: 'Durų projektas ir sąmata', fontSize: 16, bold: true },
      { text: `${projectName || 'Be pavadinimo'}${clientName ? ` · klientas: ${clientName}` : ''} · ${new Date().toLocaleDateString('lt-LT')}`, margin: [0, 2, 0, 12], color: '#555' },
      {
        columns: [
          { svg, width: 230 },
          {
            width: '*',
            stack: [
              { text: 'Parametrai', bold: true, margin: [0, 0, 0, 4] },
              { table: { widths: [90, '*'], body: params }, layout: 'lightHorizontalLines' },
              { text: 'Sąmata (Eur)', bold: true, margin: [0, 12, 0, 4] },
              { table: { widths: ['*', 70], body: priceBody }, layout: 'lightHorizontalLines' },
            ],
          },
        ],
        columnGap: 16,
      },
      { text: 'Alfa versija. Kainos yra pavyzdinės ir nėra komercinis pasiūlymas.', margin: [0, 16, 0, 0], fontSize: 8, color: '#777' },
    ],
  };
  const file = (projectName || 'durys').replace(/[^\p{L}\p{N}_-]+/gu, '_');
  pdfMake.createPdf(doc).download(`${file}.pdf`);
}
