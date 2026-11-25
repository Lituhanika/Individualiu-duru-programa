import { findHeight, findSize, frameOuter, type Catalog, type DoorConfig } from '@duru/shared';

interface Props {
  catalog: Catalog;
  config: DoorConfig;
  /** false – anga per maža, kontūras rodomas raudonai. */
  openingOk?: boolean;
  /** Išoriniai SVG matmenys pikseliais (PDF eksportui). Be jų brėžinys užima visą konteinerio plotį. */
  pixelWidth?: number;
}

const FONT = 55;
const darken = (hex: string, k = 0.8): string => {
  const n = parseInt(hex.slice(1), 16);
  const c = (s: number) => Math.round(((n >> s) & 255) * k).toString(16).padStart(2, '0');
  return `#${c(16)}${c(8)}${c(0)}`;
};

function HDim({ x1, x2, y, label }: { x1: number; x2: number; y: number; label: string }) {
  return (
    <g stroke="#333" strokeWidth={4} fill="none">
      <line x1={x1} y1={y} x2={x2} y2={y} />
      <line x1={x1} y1={y - 30} x2={x1} y2={y + 30} />
      <line x1={x2} y1={y - 30} x2={x2} y2={y + 30} />
      <text x={(x1 + x2) / 2} y={y - 18} textAnchor="middle" fontSize={FONT} fill="#111" stroke="none" fontFamily="Arial">
        {label}
      </text>
    </g>
  );
}

function VDim({ y1, y2, x, label }: { y1: number; y2: number; x: number; label: string }) {
  const cy = (y1 + y2) / 2;
  return (
    <g stroke="#333" strokeWidth={4} fill="none">
      <line x1={x} y1={y1} x2={x} y2={y2} />
      <line x1={x - 30} y1={y1} x2={x + 30} y2={y1} />
      <line x1={x - 30} y1={y2} x2={x + 30} y2={y2} />
      <text x={x - 18} y={cy} textAnchor="middle" fontSize={FONT} fill="#111" stroke="none" fontFamily="Arial"
        transform={`rotate(-90 ${x - 18} ${cy})`}>
        {label}
      </text>
    </g>
  );
}

/** Durų brėžinys: priekinis vaizdas su matmenimis ir planas su varstymo kryptimi (FR6). */
export function DoorDrawing({ catalog, config, openingOk = true, pixelWidth }: Props) {
  const size = findSize(catalog, config.sizeCode);
  const height = findHeight(catalog, config.heightCode);
  const finish = catalog.finishes.find((f) => f.id === config.finishId);
  const model = catalog.models.find((m) => m.id === config.modelId);
  if (!size || !height) return <p className="muted">Pasirinkite dydį ir aukštį.</p>;

  const p = catalog.geometry.frameProfileMm;
  const { widthMm: W, heightMm: H } = frameOuter(catalog, size, height);
  const L = size.leafWidthMm;
  const LH = height.leafHeightMm;
  const left = config.hingeSide === 'kairines';
  const reverse = config.swing === 'atvirkstinis';
  const leafColor = finish?.color ?? '#ddd';
  const has = (id: string) => config.optionIds.includes(id);

  // Priekinis vaizdas
  const hingeX = left ? p - 8 : p + L - 8;
  const hingeYs = [p + 200, p + LH - 300, ...(has('trecias-vyris') ? [p + LH / 2 - 50] : [])];
  const handleX = left ? p + L - 75 : p + 75;
  const handleY = H - 1000;
  const lever = left ? { x: handleX - 150, w: 150 } : { x: handleX, w: 150 };

  // Plano vaizdas
  const wall = Math.max(40, config.wallThicknessMm);
  const planTop = H + 520 + (reverse ? L : 0);
  const face = reverse ? planTop : planTop + wall; // sienos plokštuma, į kurią atsidaro varčia
  const hx = left ? p : W - p;
  const openEndY = reverse ? face - L : face + L;
  const closedEndX = left ? hx + L : hx - L;
  const sweep = left === !reverse ? 1 : 0;
  const bottom = planTop + wall + (reverse ? 0 : L) + 120;

  const ow = config.openingWidthMm ?? null;
  const oh = config.openingHeightMm ?? null;
  const vbX = -320;
  const vbY = -160;
  const vbW = W + 320 + 560;
  const vbH = bottom - vbY;

  return (
    <svg
      xmlns="http://www.w3.org/2000/svg"
      viewBox={`${vbX} ${vbY} ${vbW} ${vbH}`}
      width={pixelWidth ?? '100%'}
      height={pixelWidth ? Math.round((pixelWidth * vbH) / vbW) : undefined}
      role="img"
      aria-label={`Durų brėžinys: ${model?.name ?? ''}, ${L} × ${LH} mm`}
    >
      <rect x={vbX} y={vbY} width={vbW} height={vbH} fill="#ffffff" />
      <text x={vbX + 20} y={vbY + 70} fontSize={FONT} fontFamily="Arial" fill="#555">
        Priekinis vaizdas (iš varstymo pusės)
      </text>

      {ow != null && oh != null && (
        <rect x={(W - ow) / 2} y={H - oh} width={ow} height={oh} fill="none"
          stroke={openingOk ? '#888' : '#c62828'} strokeWidth={5} strokeDasharray="30 20" />
      )}

      {/* Stakta */}
      <path d={`M0 ${H} V0 H${W} V${H} H${W - p} V${p} H${p} V${H} Z`} fill={darken(leafColor)} stroke="#222" strokeWidth={5} />
      {/* Varčia */}
      <rect x={p} y={p} width={L} height={LH} fill={leafColor} stroke="#222" strokeWidth={5} />

      {model?.construction === 'remine' && (
        <g fill="none" stroke={darken(leafColor, 0.6)} strokeWidth={6}>
          <rect x={p + 110} y={p + 150} width={L - 220} height={LH * 0.45 - 150} />
          <rect x={p + 110} y={p + LH * 0.52} width={L - 220} height={LH * 0.48 - 150} />
        </g>
      )}
      {model?.construction === 'istiklinta' && (
        <rect x={p + 140} y={p + 180} width={L - 280} height={LH * 0.62 - 180} fill="#d6ecf7" stroke="#5f8fa8" strokeWidth={6} />
      )}

      {has('ventiliacija') && (
        <g stroke="#333" strokeWidth={6}>
          <rect x={p + L / 2 - 150} y={p + LH - 190} width={300} height={90} fill="#eee" />
          {[0, 1, 2, 3].map((i) => (
            <line key={i} x1={p + L / 2 - 120} x2={p + L / 2 + 120} y1={p + LH - 170 + i * 17} y2={p + LH - 170 + i * 17} />
          ))}
        </g>
      )}
      {has('slenkstis') && <rect x={p + 20} y={p + LH - 18} width={L - 40} height={14} fill="#555" />}

      {hingeYs.map((y) => (
        <rect key={y} x={hingeX} y={y} width={16} height={100} fill="#666" />
      ))}
      <g fill="#555">
        <circle cx={handleX} cy={handleY} r={32} />
        <rect x={lever.x} y={handleY - 12} width={lever.w} height={24} rx={10} />
        {has('magnetine-spyna') && <rect x={handleX - 10} y={handleY + 90} width={20} height={45} rx={6} />}
      </g>

      {/* Grindys */}
      <line x1={-250} x2={W + 250} y1={H} y2={H} stroke="#222" strokeWidth={6} />

      <HDim x1={0} x2={W} y={H + 190} label={`${W} mm (stakta)`} />
      <HDim x1={p} x2={p + L} y={H + 360} label={`${L} mm (varčia)`} />
      <VDim y1={0} y2={H} x={W + 200} label={`${H} mm (stakta)`} />
      <VDim y1={p} y2={H} x={W + 380} label={`${LH} mm (varčia)`} />

      {/* Planas */}
      <text x={vbX + 20} y={planTop - (reverse ? L : 0) - 60} fontSize={FONT} fontFamily="Arial" fill="#555">
        Planas: {left ? 'kairinės' : 'dešininės'}, {reverse ? 'atvirkštinis' : 'standartinis'} varstymas, siena {config.wallThicknessMm} mm
      </text>
      <g fill="#cfcfcf" stroke="#444" strokeWidth={4}>
        <rect x={-250} y={planTop} width={250} height={wall} />
        <rect x={W} y={planTop} width={250} height={wall} />
      </g>
      <g fill={darken(leafColor)} stroke="#222" strokeWidth={4}>
        <rect x={0} y={planTop} width={p} height={wall} />
        <rect x={W - p} y={planTop} width={p} height={wall} />
      </g>
      <line x1={hx} y1={face} x2={hx} y2={openEndY} stroke="#222" strokeWidth={14} />
      <path d={`M${closedEndX} ${face} A ${L} ${L} 0 0 ${sweep} ${hx} ${openEndY}`} fill="none" stroke="#777" strokeWidth={4} strokeDasharray="20 14" />
    </svg>
  );
}
