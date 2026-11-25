import { mkdirSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { createApp } from './app';
import { Repository } from './db';

const here = dirname(fileURLToPath(import.meta.url));
const dataDir = join(here, '..', 'data');
mkdirSync(dataDir, { recursive: true });

// Jei naudotojų dar nėra, sukuriamas administratorius „admin“ (slaptažodis – ADMIN_PASSWORD arba „admin12345“).
const repo = new Repository(process.env.DB_FILE ?? join(dataDir, 'duru.db'), { adminPassword: process.env.ADMIN_PASSWORD });
const port = Number(process.env.PORT ?? 3001);

createApp(repo).listen(port, () => {
  console.log(`API veikia: http://localhost:${port}/api`);
});
