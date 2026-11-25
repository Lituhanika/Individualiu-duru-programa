import { useEffect, useRef, useState } from 'react';
import * as THREE from 'three';
import { OrbitControls } from 'three/examples/jsm/controls/OrbitControls.js';
import { RoomEnvironment } from 'three/examples/jsm/environments/RoomEnvironment.js';
import { buildDoorModel3D, type Catalog, type DoorConfig, type DoorModel3D, type Material3D, type Part3D } from '@duru/shared';

interface Props {
  catalog: Catalog;
  config: DoorConfig;
}

const MM = 0.001; // modelis – milimetrais, scena – metrais

const darken = (hex: string, k: number) => new THREE.Color(hex).multiplyScalar(k);

/** Rankenos spalva pagal pavadinimą (katalogas spalvos rankenoms nesaugo). */
function handleColor(name: string): THREE.Color {
  const n = name.toLowerCase();
  if (n.includes('juod')) return new THREE.Color('#1f1f1f');
  if (n.includes('auks') || n.includes('aukso')) return new THREE.Color('#c9a227');
  return new THREE.Color('#b8bcc2');
}

function makeMaterials(finishColor: string, handle: THREE.Color, env: THREE.Texture | null): Record<Material3D | 'handle', THREE.Material> {
  const all: Record<Material3D | 'handle', THREE.MeshStandardMaterial> = {
    frame: new THREE.MeshStandardMaterial({ color: darken(finishColor, 0.82), roughness: 0.7 }),
    leaf: new THREE.MeshStandardMaterial({ color: finishColor, roughness: 0.6 }),
    panel: new THREE.MeshStandardMaterial({ color: darken(finishColor, 0.9), roughness: 0.6 }),
    glass: new THREE.MeshPhysicalMaterial({ color: '#cfe8f5', transparent: true, opacity: 0.35, roughness: 0.05, metalness: 0 }),
    metal: new THREE.MeshStandardMaterial({ color: '#a9adb3', metalness: 0.8, roughness: 0.35 }),
    handle: new THREE.MeshStandardMaterial({ color: handle, metalness: 0.85, roughness: 0.3 }),
    grille: new THREE.MeshStandardMaterial({ color: '#4a4a4a', roughness: 0.8 }),
    seal: new THREE.MeshStandardMaterial({ color: '#2b2b2b', roughness: 0.9 }),
    wall: new THREE.MeshStandardMaterial({ color: '#e9e6e0', roughness: 0.95 }),
    floor: new THREE.MeshStandardMaterial({ color: '#cbbfae', roughness: 0.9 }),
  };
  // Aplinkos atspindžiai – tik metalui ir stiklui; kitos medžiagos apšviečiamos įprastomis šviesomis.
  for (const m of [all.metal, all.handle, all.glass]) m.envMap = env;
  return all;
}

function makeMesh(part: Part3D, materials: ReturnType<typeof makeMaterials>): THREE.Mesh {
  const isHandle = /^(rozete|kaklelis|svirtis)-/.test(part.id);
  const material = isHandle ? materials.handle : materials[part.material];
  let geometry: THREE.BufferGeometry;
  if (part.shape === 'box') {
    const [x, y, z] = part.size;
    geometry = new THREE.BoxGeometry(x * MM, y * MM, z * MM);
  } else {
    const [r, len] = part.size;
    geometry = new THREE.CylinderGeometry(r * MM, r * MM, len * MM, 24);
  }
  const mesh = new THREE.Mesh(geometry, material);
  if (part.shape === 'cylinder' && part.axis === 'z') mesh.rotation.x = Math.PI / 2;
  if (part.shape === 'cylinder' && part.axis === 'x') mesh.rotation.z = Math.PI / 2;
  mesh.position.set(part.position[0] * MM, part.position[1] * MM, part.position[2] * MM);
  mesh.castShadow = part.material !== 'floor' && part.material !== 'glass';
  mesh.receiveShadow = part.material === 'floor' || part.material === 'wall';
  return mesh;
}

function disposeGroup(group: THREE.Object3D) {
  const materials = new Set<THREE.Material>();
  group.traverse((o) => {
    if (o instanceof THREE.Mesh) {
      o.geometry.dispose();
      materials.add(o.material as THREE.Material);
    }
  });
  materials.forEach((m) => m.dispose());
}

interface SceneCtx {
  renderer: THREE.WebGLRenderer;
  scene: THREE.Scene;
  camera: THREE.PerspectiveCamera;
  controls: OrbitControls;
  door: THREE.Group | null;
  env: THREE.Texture;
  leaf: THREE.Group | null;
  model: DoorModel3D | null;
  render: () => void;
  fit: () => void;
}

/** 3D durų peržiūra (FR12): sukama pele, varčią galima atidaryti slankikliu. */
export default function Door3D({ catalog, config }: Props) {
  const host = useRef<HTMLDivElement>(null);
  const ctx = useRef<SceneCtx | null>(null);
  const [angle, setAngle] = useState(25);
  const [error, setError] = useState('');

  // Scenos sukūrimas vieną kartą.
  useEffect(() => {
    const el = host.current;
    if (!el) return;
    let renderer: THREE.WebGLRenderer;
    try {
      renderer = new THREE.WebGLRenderer({ antialias: true });
    } catch {
      setError('Naršyklė nepalaiko WebGL – 3D peržiūra negalima.');
      return;
    }
    renderer.setPixelRatio(Math.min(window.devicePixelRatio, 2));
    renderer.shadowMap.enabled = true;
    renderer.shadowMap.type = THREE.PCFShadowMap;
    el.appendChild(renderer.domElement);

    const scene = new THREE.Scene();
    scene.background = new THREE.Color('#f3f4f6');
    // Aplinkos atspindžiai, kad metalinė furnitūra atrodytų kaip metalas.
    const pmrem = new THREE.PMREMGenerator(renderer);
    const envTexture = pmrem.fromScene(new RoomEnvironment(), 0.04).texture;
    pmrem.dispose();
    scene.add(new THREE.HemisphereLight('#ffffff', '#b9b2a6', 1.6));
    const sun = new THREE.DirectionalLight('#ffffff', 2.2);
    sun.position.set(2.5, 4, 3.5);
    sun.castShadow = true;
    sun.shadow.mapSize.set(2048, 2048);
    Object.assign(sun.shadow.camera, { left: -3, right: 3, top: 3, bottom: -3, near: 0.5, far: 15 });
    scene.add(sun);

    const camera = new THREE.PerspectiveCamera(35, 1, 0.05, 50);
    const controls = new OrbitControls(camera, renderer.domElement);
    controls.maxPolarAngle = Math.PI * 0.52;
    controls.minDistance = 0.8;
    controls.maxDistance = 10;

    const render = () => renderer.render(scene, camera);
    const fit = () => {
      const m = ctx.current?.model;
      const w = (m?.frame.widthMm ?? 900) * MM;
      const h = (m?.frame.heightMm ?? 2100) * MM;
      // Žiūrima iš priekio (+z), kaip 2D priekiniame vaizde; atvirkštinė varčia atsidaro tolyn.
      controls.target.set(w / 2, h * 0.48, 0);
      camera.position.set(w / 2 + 1.5, h * 0.62, 3.6);
      controls.update();
      render();
    };
    controls.addEventListener('change', render);

    const resize = () => {
      const { clientWidth: w, clientHeight: h } = el;
      if (!w || !h) return;
      renderer.setSize(w, h);
      camera.aspect = w / h;
      camera.updateProjectionMatrix();
      render();
    };
    const ro = new ResizeObserver(resize);
    ro.observe(el);

    ctx.current = { renderer, scene, camera, controls, env: envTexture, door: null, leaf: null, model: null, render, fit };
    resize();

    return () => {
      ro.disconnect();
      controls.dispose();
      if (ctx.current?.door) disposeGroup(ctx.current.door);
      envTexture.dispose();
      renderer.dispose();
      renderer.domElement.remove();
      ctx.current = null;
    };
  }, []);

  // Modelio perkūrimas pakeitus parametrus (NFR1 – be serverio užklausų).
  useEffect(() => {
    const c = ctx.current;
    if (!c) return;
    const first = c.model == null;
    const prev = c.model;
    if (c.door) {
      c.scene.remove(c.door);
      disposeGroup(c.door);
    }
    const model = buildDoorModel3D(catalog, config);
    c.model = model;
    c.door = null;
    c.leaf = null;
    if (model) {
      const finish = catalog.finishes.find((f) => f.id === config.finishId)?.color ?? '#dddddd';
      const handle = catalog.handles.find((h) => h.id === config.handleId)?.name ?? '';
      const materials = makeMaterials(finish, handleColor(handle), c.env);
      const door = new THREE.Group();
      const leaf = new THREE.Group();
      leaf.position.set(model.pivot[0] * MM, model.pivot[1] * MM, model.pivot[2] * MM);
      for (const part of model.parts) (part.moving ? leaf : door).add(makeMesh(part, materials));
      door.add(leaf);
      // Nepanaudotos medžiagos (pvz., stiklas aklinoms durims) išmetamos iš karto.
      const used = new Set<THREE.Material>();
      door.traverse((o) => o instanceof THREE.Mesh && used.add(o.material as THREE.Material));
      Object.values(materials).forEach((m) => !used.has(m) && m.dispose());
      c.scene.add(door);
      c.door = door;
      c.leaf = leaf;
      leaf.rotation.y = (model.openSign * angle * Math.PI) / 180;
    }
    // Kamera perstatoma tik pirmą kartą arba pasikeitus durų matmenims.
    if (first || prev?.frame.widthMm !== model?.frame.widthMm || prev?.frame.heightMm !== model?.frame.heightMm) c.fit();
    else c.render();
    // eslint-disable-next-line react-hooks/exhaustive-deps -- kampas taikomas atskirame efekte
  }, [catalog, config]);

  useEffect(() => {
    const c = ctx.current;
    if (!c?.leaf || !c.model) return;
    c.leaf.rotation.y = (c.model.openSign * angle * Math.PI) / 180;
    c.render();
  }, [angle]);

  if (error) return <div className="msg warn">{error}</div>;

  return (
    <div className="door3d">
      <div ref={host} className="door3d-canvas" aria-label="3D durų peržiūra" role="img" />
      <div className="door3d-controls">
        <label className="check">
          Atidarymas
          <input type="range" min={0} max={95} value={angle} onChange={(e) => setAngle(Number(e.target.value))} />
          <span className="muted">{angle}°</span>
        </label>
        <button type="button" onClick={() => ctx.current?.fit()}>Atstatyti vaizdą</button>
      </div>
      <div className="muted">Sukite vaizdą pele (kairysis mygtukas), artinkite ratuku, stumkite – dešiniuoju mygtuku.</div>
    </div>
  );
}
