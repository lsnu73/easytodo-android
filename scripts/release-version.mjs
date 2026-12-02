import { spawnSync } from "node:child_process";
import { readFileSync, writeFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "..");

export const VERSION_FILES = {
  gradleProperties: "gradle.properties",
};

const VERSION_NAME_KEY = "appVersionName";
const VERSION_CODE_KEY = "appVersionCode";
const STABLE_VERSION = /^(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)$/;
const MAX_VERSION_CODE = 2100000000;
const USAGE = "Usage: release-version.mjs <x.y.z> [--commit] [--tag] | --check [vX.Y.Z]";

function requireVersion(version) {
  if (!STABLE_VERSION.test(version)) {
    throw new Error(`Expected a stable x.y.z version, received: ${version}`);
  }
}

// Keep in sync with .github/workflows/release.yml: major * 10000 + minor * 100 + patch.
export function versionCodeFor(version) {
  requireVersion(version);
  const [major, minor, patch] = version.split(".").map(Number);
  if (minor > 99 || patch > 99) {
    throw new Error(`Minor and patch must be 0-99 so the versionCode stays increasing: ${version}`);
  }
  const code = major * 10000 + minor * 100 + patch;
  if (code <= 0 || code > MAX_VERSION_CODE) {
    throw new Error(`versionCode ${code} from ${version} is outside the Android range 1-${MAX_VERSION_CODE}`);
  }
  return code;
}

function propertyPattern(key) {
  return new RegExp(`^([ \\t]*${key}[ \\t]*=[ \\t]*)([^\\r\\n]*?)([ \\t]*\\r?)$`, "gm");
}

function readProperty(text, key, file) {
  const matches = [...text.matchAll(propertyPattern(key))];
  if (matches.length !== 1) {
    throw new Error(`${file} must define ${key} exactly once, found ${matches.length}`);
  }
  return matches[0][2];
}

function updateProperty(text, key, value) {
  const pattern = propertyPattern(key);
  const matches = [...text.matchAll(pattern)];
  if (matches.length > 1) {
    throw new Error(`${VERSION_FILES.gradleProperties} must define ${key} exactly once, found ${matches.length}`);
  }
  if (matches.length === 1) return text.replace(pattern, `$1${value}$3`);
  const eol = text.includes("\r\n") ? "\r\n" : "\n";
  const separator = text === "" || text.endsWith("\n") ? "" : eol;
  return `${text}${separator}${key}=${value}${eol}`;
}

export function readVersionFiles(repositoryRoot = root) {
  return Object.fromEntries(
    Object.entries(VERSION_FILES).map(([key, file]) => [
      key,
      readFileSync(resolve(repositoryRoot, file), "utf8"),
    ]),
  );
}

export function inspectVersions(files) {
  const file = VERSION_FILES.gradleProperties;
  const version = readProperty(files.gradleProperties, VERSION_NAME_KEY, file);
  const code = readProperty(files.gradleProperties, VERSION_CODE_KEY, file);
  if (!/^[1-9]\d*$/.test(code)) {
    throw new Error(`Invalid ${VERSION_CODE_KEY} in ${file}: ${code}`);
  }
  return { version, versionCode: Number(code) };
}

export function assertVersionConsistency(files, expectedTag) {
  const { version, versionCode } = inspectVersions(files);
  if (!STABLE_VERSION.test(version)) {
    throw new Error(`Invalid ${VERSION_NAME_KEY} in ${VERSION_FILES.gradleProperties}: ${version}`);
  }
  const expectedCode = versionCodeFor(version);
  if (versionCode !== expectedCode) {
    throw new Error(`${VERSION_CODE_KEY} is ${versionCode}, but ${version} requires ${expectedCode}`);
  }
  if (expectedTag) {
    const tagVersion = expectedTag.startsWith("v") ? expectedTag.slice(1) : expectedTag;
    if (tagVersion !== version) {
      throw new Error(`Release tag ${expectedTag} does not match version ${version}`);
    }
  }
  return version;
}

export function updateVersions(files, version) {
  const code = versionCodeFor(version);
  let gradleProperties = updateProperty(files.gradleProperties, VERSION_NAME_KEY, version);
  gradleProperties = updateProperty(gradleProperties, VERSION_CODE_KEY, String(code));
  const updated = { gradleProperties };
  assertVersionConsistency(updated, `v${version}`);
  return updated;
}

function parseArgs(args) {
  const options = { check: false, commit: false, tag: false, positional: [] };
  for (const arg of args) {
    if (arg === "--check") options.check = true;
    else if (arg === "--commit") options.commit = true;
    else if (arg === "--tag") options.tag = true;
    else if (arg.startsWith("--")) throw new Error(`Unknown option: ${arg}`);
    else options.positional.push(arg);
  }
  if (options.positional.length > 1 || (options.check && (options.commit || options.tag))) {
    throw new Error(USAGE);
  }
  if (options.tag && !options.commit) {
    throw new Error("--tag requires --commit");
  }
  if (!options.check && options.positional.length !== 1) {
    throw new Error(USAGE);
  }
  return options;
}

function runGit(repositoryRoot, args, allowedStatuses = [0]) {
  const result = spawnSync("git", args, {
    cwd: repositoryRoot,
    encoding: "utf8",
    stdio: ["ignore", "pipe", "pipe"],
  });
  if (result.error) throw new Error(`Could not run git: ${result.error.message}`);
  if (!allowedStatuses.includes(result.status)) {
    const detail = result.stderr.trim() || result.stdout.trim();
    throw new Error(`git ${args.join(" ")} failed${detail ? `:\n${detail}` : ""}`);
  }
  return result;
}

function prepareGitRelease(repositoryRoot, version, tag) {
  if (runGit(repositoryRoot, ["status", "--porcelain"]).stdout.trim()) {
    throw new Error("The worktree must be clean before creating a release commit");
  }
  if (tag) {
    const existing = runGit(
      repositoryRoot,
      ["show-ref", "--verify", "--quiet", `refs/tags/v${version}`],
      [0, 1],
    );
    if (existing.status === 0) throw new Error(`Tag v${version} already exists`);
  }
}

function commitAndTag(repositoryRoot, version, tag) {
  const files = Object.values(VERSION_FILES);
  runGit(repositoryRoot, ["add", "--", ...files]);
  runGit(repositoryRoot, ["commit", "-m", `chore(release): v${version}`, "--", ...files]);
  if (tag) runGit(repositoryRoot, ["tag", "-a", `v${version}`, "-m", `v${version}`]);
}

export function runCli(args, repositoryRoot = root) {
  const options = parseArgs(args);
  const files = readVersionFiles(repositoryRoot);
  if (options.check) {
    const version = assertVersionConsistency(files, options.positional[0]);
    const tag = options.positional[0] ? ` and ${options.positional[0]}` : "";
    console.log(`Version ${version} is consistent${tag}`);
    return;
  }

  const version = options.positional[0];
  const updated = updateVersions(files, version);
  const changed = Object.keys(VERSION_FILES).filter((key) => updated[key] !== files[key]);
  if (changed.length === 0 && (options.commit || options.tag)) {
    throw new Error(`Version is already ${version}; no release commit was created`);
  }
  if (options.commit) prepareGitRelease(repositoryRoot, version, options.tag);
  for (const key of changed) {
    writeFileSync(resolve(repositoryRoot, VERSION_FILES[key]), updated[key], "utf8");
  }
  assertVersionConsistency(readVersionFiles(repositoryRoot), `v${version}`);
  if (options.commit) commitAndTag(repositoryRoot, version, options.tag);

  if (changed.length === 0) console.log(`Version is already ${version}`);
  else console.log(`Updated ${VERSION_FILES.gradleProperties} to ${version} (${VERSION_CODE_KEY}=${versionCodeFor(version)})`);
  if (options.commit) console.log(`Created commit chore(release): v${version}`);
  if (options.tag) console.log(`Created tag v${version}; push with: git push --follow-tags`);
}

const isMain = process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url);
if (isMain) {
  try {
    runCli(process.argv.slice(2));
  } catch (error) {
    process.stderr.write(`${error.message}\n`);
    process.exitCode = 1;
  }
}