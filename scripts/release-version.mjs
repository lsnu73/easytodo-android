import { spawnSync } from "node:child_process";
import { readFileSync, writeFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { createInterface } from "node:readline/promises";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "..");

export const VERSION_FILES = {
  gradleProperties: "gradle.properties",
};

const VERSION_NAME_KEY = "appVersionName";
const VERSION_CODE_KEY = "appVersionCode";
const STABLE_VERSION = /^(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)$/;
const MAX_VERSION_CODE = 2100000000;
const USAGE = `用法：
  node scripts/release-version.mjs <版本> [--tag] [--commit]
  node scripts/release-version.mjs --major|--minor|--patch [--tag] [--commit]
  node scripts/release-version.mjs --check [版本]
  node scripts/release-version.mjs

模式：
  默认        只更新 gradle.properties 的 appVersionName 和 appVersionCode
  --tag       更新版本并创建 Git 标签 v<版本>，不提交版本文件
  --commit    更新版本、提交版本文件并创建 Git 标签（包含 --tag）

快捷累加：
  --major, -M  大版本 +1
  --minor, -m  中版本 +1
  --patch, -p  小版本 +1

其他：
  --check [版本]  只检查 gradle.properties 与可选版本/标签是否一致
  --help, -h      显示本说明
  版本可以带 V/v 前缀，必须是 x.y.z，且大于当前版本。`;

function normalizeVersionInput(value) {
  const trimmed = String(value ?? "").trim();
  const withoutPrefix = trimmed.startsWith("v") || trimmed.startsWith("V") ? trimmed.slice(1) : trimmed;
  if (!STABLE_VERSION.test(withoutPrefix)) {
    throw new Error(`版本号必须是 x.y.z，可以带 V/v 前缀，收到：${value}`);
  }
  return withoutPrefix;
}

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
    throw new Error(`中版本和小版本必须是 0-99，否则 versionCode 无法递增：${version}`);
  }
  const code = major * 10000 + minor * 100 + patch;
  if (code <= 0 || code > MAX_VERSION_CODE) {
    throw new Error(`版本 ${version} 对应的 versionCode ${code} 超出 Android 范围 1-${MAX_VERSION_CODE}`);
  }
  return code;
}

/** 在当前版本上累加。中版本或小版本到 99 后自动进位，避免 versionCode 断言失败。 */
export function nextVersion(current, kind) {
  requireVersion(current);
  let [major, minor, patch] = current.split(".").map(Number);
  if (kind === "major") {
    major += 1;
    minor = 0;
    patch = 0;
  } else if (kind === "minor") {
    minor += 1;
    patch = 0;
    if (minor > 99) {
      major += 1;
      minor = 0;
    }
  } else if (kind === "patch") {
    patch += 1;
    if (patch > 99) {
      patch = 0;
      minor += 1;
      if (minor > 99) {
        minor = 0;
        major += 1;
      }
    }
  } else {
    throw new Error(`未知的版本累加类型：${kind}`);
  }
  return `${major}.${minor}.${patch}`;
}

export function compareVersions(left, right) {
  const a = versionParts(left);
  const b = versionParts(right);
  const size = Math.max(a.length, b.length);
  for (let index = 0; index < size; index += 1) {
    const x = a[index] ?? 0;
    const y = b[index] ?? 0;
    if (x !== y) return x > y ? 1 : -1;
  }
  return 0;
}

function versionParts(version) {
  return normalizeVersionInput(version)
    .split(".")
    .map((part) => Number(part));
}

function propertyPattern(key) {
  return new RegExp(`^([ \\t]*${key}[ \\t]*=[ \\t]*)([^\\r\\n]*?)([ \\t]*\\r?)$`, "gm");
}

function readProperty(text, key, file) {
  const matches = [...text.matchAll(propertyPattern(key))];
  if (matches.length !== 1) {
    throw new Error(`${file} 必须且只能定义 ${key}，当前找到 ${matches.length} 处`);
  }
  return matches[0][2];
}

function updateProperty(text, key, value) {
  const pattern = propertyPattern(key);
  const matches = [...text.matchAll(pattern)];
  if (matches.length > 1) {
    throw new Error(`${VERSION_FILES.gradleProperties} 必须且只能定义 ${key}，当前找到 ${matches.length} 处`);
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
    throw new Error(`${file} 中的 ${VERSION_CODE_KEY} 无效：${code}`);
  }
  return { version, versionCode: Number(code) };
}

export function assertVersionConsistency(files, expectedTag) {
  const { version, versionCode } = inspectVersions(files);
  if (!STABLE_VERSION.test(version)) {
    throw new Error(`${VERSION_FILES.gradleProperties} 中的 ${VERSION_NAME_KEY} 无效：${version}`);
  }
  const expectedCode = versionCodeFor(version);
  if (versionCode !== expectedCode) {
    throw new Error(`${VERSION_CODE_KEY} 是 ${versionCode}，但 ${version} 需要 ${expectedCode}`);
  }
  if (expectedTag) {
    const tagVersion = normalizeVersionInput(expectedTag);
    if (tagVersion !== version) {
      throw new Error(`标签 ${expectedTag} 与版本 ${version} 不一致`);
    }
  }
  return version;
}

export function updateVersions(files, version) {
  const normalized = normalizeVersionInput(version);
  const code = versionCodeFor(normalized);
  let gradleProperties = updateProperty(files.gradleProperties, VERSION_NAME_KEY, normalized);
  gradleProperties = updateProperty(gradleProperties, VERSION_CODE_KEY, String(code));
  const updated = { gradleProperties };
  assertVersionConsistency(updated, `v${normalized}`);
  return updated;
}

function parseArgs(args) {
  const options = {
    check: false,
    commit: false,
    tag: false,
    bump: null,
    help: false,
    positional: [],
  };
  for (const arg of args) {
    if (arg === "--check") options.check = true;
    else if (arg === "--commit" || arg === "-c") options.commit = true;
    else if (arg === "--tag" || arg === "-t") options.tag = true;
    else if (arg === "--major" || arg === "-M") options.bump = "major";
    else if (arg === "--minor" || arg === "-m") options.bump = "minor";
    else if (arg === "--patch" || arg === "-p") options.bump = "patch";
    else if (arg === "--help" || arg === "-h") options.help = true;
    else if (arg.startsWith("-")) throw new Error(`未知选项：${arg}\n\n${USAGE}`);
    else options.positional.push(arg);
  }
  if (options.help) return options;
  if (options.positional.length > 1) throw new Error(USAGE);
  if (options.check) {
    if (options.commit || options.tag || options.bump) throw new Error(`--check 不能与发布选项一起使用\n\n${USAGE}`);
    return options;
  }
  if (options.bump && options.positional.length > 0) {
    throw new Error(`版本号与 --major/--minor/--patch 只能二选一\n\n${USAGE}`);
  }
  if (!options.bump && options.positional.length !== 1) throw new Error(USAGE);
  if (options.commit) options.tag = true;
  return options;
}

function runGit(repositoryRoot, args, allowedStatuses = [0]) {
  const result = spawnSync("git", args, {
    cwd: repositoryRoot,
    encoding: "utf8",
    stdio: ["ignore", "pipe", "pipe"],
  });
  if (result.error) throw new Error(`无法运行 git：${result.error.message}`);
  if (!allowedStatuses.includes(result.status)) {
    const detail = result.stderr.trim() || result.stdout.trim();
    throw new Error(`git ${args.join(" ")} 失败${detail ? `：\n${detail}` : ""}`);
  }
  return result;
}

function newestVersionTag(repositoryRoot) {
  const result = runGit(repositoryRoot, ["tag", "--list"], [0, 128]);
  if (result.status !== 0) return null;
  const versions = result.stdout
    .split(/\r?\n/)
    .map((tag) => tag.trim())
    .filter((tag) => /^[vV]?\d+\.\d+\.\d+$/.test(tag))
    .map((tag) => normalizeVersionInput(tag))
    .sort(compareVersions);
  return versions.length > 0 ? versions[versions.length - 1] : null;
}

function assertVersionIncreasing(repositoryRoot, version, current, checkTags) {
  if (compareVersions(version, current) <= 0) {
    throw new Error(`新版本 ${version} 必须大于当前版本 ${current}`);
  }
  if (!checkTags) return;
  const latestTag = newestVersionTag(repositoryRoot);
  if (latestTag && compareVersions(version, latestTag) <= 0) {
    throw new Error(`新版本 ${version} 必须大于已有标签 v${latestTag}`);
  }
}

async function interactiveOptions(current, repositoryRoot) {
  if (!process.stdin.isTTY) throw new Error(USAGE);
  const latestTag = newestVersionTag(repositoryRoot);
  const base = latestTag && compareVersions(latestTag, current) > 0 ? latestTag : current;
  const readline = createInterface({ input: process.stdin, output: process.stdout });
  try {
    process.stdout.write(`当前版本：${current}\n`);
    if (latestTag && latestTag !== current) process.stdout.write(`最新标签：v${latestTag}\n`);
    process.stdout.write(`  1) 小版本 +1  -> ${nextVersion(base, "patch")}\n`);
    process.stdout.write(`  2) 中版本 +1  -> ${nextVersion(base, "minor")}\n`);
    process.stdout.write(`  3) 大版本 +1  -> ${nextVersion(base, "major")}\n`);
    process.stdout.write("  4) 手动输入版本\n");
    process.stdout.write("  0) 退出\n");
    while (true) {
      const choice = (await readline.question("请选择 [0-4]：")).trim();
      if (choice === "0") return null;
      let version;
      if (choice === "1") version = nextVersion(base, "patch");
      else if (choice === "2") version = nextVersion(base, "minor");
      else if (choice === "3") version = nextVersion(base, "major");
      else if (choice === "4") version = normalizeVersionInput(await readline.question("请输入版本（可带 V/v 前缀）："));
      else {
        process.stdout.write("请输入 0-4。\n");
        continue;
      }
      process.stdout.write("发布方式：\n");
      process.stdout.write("  1) 只更新版本文件\n");
      process.stdout.write("  2) 更新版本文件并创建 Git 标签\n");
      process.stdout.write("  3) 更新版本文件、创建 Git 标签并提交\n");
      const mode = (await readline.question("请选择 [1-3]：")).trim();
      if (!["1", "2", "3"].includes(mode)) {
        process.stdout.write("请输入 1-3。\n");
        continue;
      }
      return {
        check: false,
        help: false,
        bump: null,
        positional: [version],
        tag: mode !== "1",
        commit: mode === "3",
      };
    }
  } finally {
    readline.close();
  }
}

export async function runCli(args, repositoryRoot = root) {
  const files = readVersionFiles(repositoryRoot);
  const current = inspectVersions(files).version;
  const options = args.length === 0
    ? await interactiveOptions(current, repositoryRoot)
    : parseArgs(args);
  if (!options) return;
  if (options.help) {
    process.stdout.write(`${USAGE}\n`);
    return;
  }
  if (options.check) {
    const version = assertVersionConsistency(files, options.positional[0]);
    const tag = options.positional[0] ? `，标签 ${options.positional[0]}` : "";
    process.stdout.write(`版本 ${version} 一致${tag}\n`);
    return;
  }

  const version = options.bump ? nextVersion(current, options.bump) : normalizeVersionInput(options.positional[0]);
  assertVersionIncreasing(repositoryRoot, version, current, true);

  if (options.tag) {
    const existing = runGit(
      repositoryRoot,
      ["show-ref", "--verify", "--quiet", `refs/tags/v${version}`],
      [0, 1],
    );
    if (existing.status === 0) throw new Error(`标签 v${version} 已存在`);
  }
  if (options.commit && runGit(repositoryRoot, ["status", "--porcelain"]).stdout.trim()) {
    throw new Error("提交发布版本前工作区必须干净，请先提交其他改动");
  }

  const updated = updateVersions(files, version);
  const changed = Object.keys(VERSION_FILES).filter((key) => updated[key] !== files[key]);
  if (changed.length === 0) throw new Error(`版本已经是 ${version}，没有可写入的改动`);
  for (const key of changed) {
    writeFileSync(resolve(repositoryRoot, VERSION_FILES[key]), updated[key], "utf8");
  }
  assertVersionConsistency(readVersionFiles(repositoryRoot), `v${version}`);

  if (options.commit) {
    runGit(repositoryRoot, ["add", "--", VERSION_FILES.gradleProperties]);
    runGit(repositoryRoot, [
      "commit",
      "-m",
      `chore(release): v${version}`,
      "--",
      VERSION_FILES.gradleProperties,
    ]);
    runGit(repositoryRoot, ["tag", "-a", `v${version}`, "-m", `v${version}`]);
  } else if (options.tag) {
    runGit(repositoryRoot, ["tag", "-a", `v${version}`, "-m", `v${version}`]);
  }

  process.stdout.write(
    `已更新 ${VERSION_FILES.gradleProperties} 到 v${version}（${VERSION_CODE_KEY}=${versionCodeFor(version)}）\n`,
  );
  if (options.commit) {
    process.stdout.write(`已提交 chore(release): v${version}，并创建标签 v${version}\n`);
    process.stdout.write("推送：git push --follow-tags\n");
  } else if (options.tag) {
    process.stdout.write(`已创建标签 v${version}，未提交版本文件\n`);
    process.stdout.write("注意：标签指向当前提交，发布工作流的版本校验会失败；需要发布请使用 --commit。\n");
  }
}

const isMain = process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url);
if (isMain) {
  runCli(process.argv.slice(2)).catch((error) => {
    process.stderr.write(`${error.message}\n`);
    process.exitCode = 1;
  });
}