const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs/promises');
const os = require('node:os');
const path = require('node:path');
const { spawnSync } = require('node:child_process');

const script = path.join(__dirname, 'deploy-jigasi.sh');

function run(env = {}, args = []) {
  const bash = process.platform === 'win32'
    ? 'D:/Program Files/Git/bin/bash.exe'
    : 'bash';
  const bashScript = process.platform === 'win32'
    ? script.replace(/^([A-Za-z]):/, (_, drive) => `/${drive.toLowerCase()}`).replace(/\\/g, '/')
    : script;
  const shellEnv = { ...process.env, ...env };
  if (process.platform === 'win32' && shellEnv.JIGASI_ARCHIVE) {
    shellEnv.JIGASI_ARCHIVE = shellEnv.JIGASI_ARCHIVE
      .replace(/^([A-Za-z]):/, (_, drive) => `/${drive.toLowerCase()}`)
      .replace(/\\/g, '/');
  }
  return spawnSync(bash, [bashScript, ...args], {
    encoding: 'utf8',
    env: shellEnv,
  });
}

function createArchive(directory, filename) {
  const fsSync = require('node:fs');
  fsSync.mkdirSync(path.join(directory, 'lib'), { recursive: true });
  fsSync.writeFileSync(path.join(directory, 'jigasi.sh'), '#!/bin/bash\n');
  fsSync.writeFileSync(path.join(directory, 'jigasi.jar'), 'jar bytes');
  fsSync.writeFileSync(path.join(directory, 'lib', 'dependency.jar'), 'lib bytes');
  const result = spawnSync(process.platform === 'win32' ? 'tar.exe' : 'tar',
    ['--force-local', '-czf', filename, '-C', directory, 'jigasi.sh', 'jigasi.jar', 'lib'],
    { encoding: 'utf8' });
  assert.equal(result.status, 0, `${result.stderr}\n${result.stdout}`);
}

const target = {
  JIGASI_HOST: 'jigasi.example.test',
  JIGASI_SSH_USER: 'deploy',
  JIGASI_INSTALL_DIR: '/opt/jigasi',
  JIGASI_SERVICE: 'jigasi.service',
};

test('prints usage and required deployment metadata in help', () => {
  const result = run({}, ['--help']);
  assert.equal(result.status, 0, result.stderr);
  assert.match(result.stdout, /JIGASI_ARCHIVE/);
  assert.match(result.stdout, /JIGASI_HOST/);
  assert.match(result.stdout, /JIGASI_INSTALL_DIR/);
  assert.match(result.stdout, /JIGASI_SERVICE/);
});

test('rejects missing archive and target metadata', () => {
  const missing = run({ ...target, JIGASI_ARCHIVE: 'missing.tar.gz' });
  assert.notEqual(missing.status, 0);
  assert.match(missing.stderr, /not found/i);

  const directory = require('node:fs').mkdtempSync(path.join(os.tmpdir(), 'jigasi-deploy-test-'));
  const archive = path.join(directory, 'cloudmeet-jigasi-1.2.3.tar.gz');
  createArchive(directory, archive);
  try {
    const noTarget = run({ JIGASI_ARCHIVE: archive });
    assert.notEqual(noTarget.status, 0);
    assert.match(noTarget.stderr, /JIGASI_HOST/);
  } finally {
    require('node:fs').rmSync(directory, { recursive: true, force: true });
  }
});

test('validates the release archive name and prints a preflight target summary', () => {
  const directory = require('node:fs').mkdtempSync(path.join(os.tmpdir(), 'jigasi-deploy-test-'));
  const archive = path.join(directory, 'cloudmeet-jigasi-1.2.3.tar.gz');
  createArchive(directory, archive);
  const env = { ...target, JIGASI_ARCHIVE: archive };
  try {
    const result = run(env);
    assert.equal(result.status, 0, result.stderr);
    assert.match(result.stdout, /version:\s*1\.2\.3/);
    assert.match(result.stdout, /jigasi\.example\.test/);
    assert.match(result.stdout, /\/opt\/jigasi/);
    assert.match(result.stdout, /jigasi\.service/);
    assert.match(result.stdout, /ssh-mcp-server/);

    const invalidArchive = path.join(directory, 'cloudmeet-jigasi-bad.tar.gz');
    createArchive(directory, invalidArchive);
    const invalid = run({ ...env, JIGASI_ARCHIVE: invalidArchive });
    assert.notEqual(invalid.status, 0);
    assert.match(invalid.stderr, /archive name/i);
  } finally {
    require('node:fs').rmSync(directory, { recursive: true, force: true });
  }
});

test('rejects a corrupt archive or one without the runnable package layout', () => {
  const directory = require('node:fs').mkdtempSync(path.join(os.tmpdir(), 'jigasi-deploy-test-'));
  const archive = path.join(directory, 'cloudmeet-jigasi-1.2.3.tar.gz');
  const env = { ...target, JIGASI_ARCHIVE: archive };
  try {
    require('node:fs').writeFileSync(archive, 'not a gzip archive');
    const corrupt = run(env);
    assert.notEqual(corrupt.status, 0);

    createArchive(directory, archive);
    const source = path.join(directory, 'README.txt');
    require('node:fs').writeFileSync(source, 'not the package');
    const packed = spawnSync(process.platform === 'win32' ? 'tar.exe' : 'tar',
      ['--force-local', '-czf', archive, '-C', directory, 'README.txt'], { encoding: 'utf8' });
    assert.equal(packed.status, 0, packed.stderr);
    const wrongContents = run(env);
    assert.notEqual(wrongContents.status, 0);
    assert.match(wrongContents.stderr, /jigasi\.sh launcher|package/i);
  } finally {
    require('node:fs').rmSync(directory, { recursive: true, force: true });
  }
});

test('does not invoke ssh, scp, systemctl or remote execution', async () => {
  const source = await fs.readFile(script, 'utf8');
  assert.doesNotMatch(source, /(?:^|\s)(?:ssh|scp|systemctl)(?:\s|$)/m);
  assert.doesNotMatch(source, /remote execution/i);
});
