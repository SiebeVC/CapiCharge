// PreToolUse hook: runs the Gradle unit tests before any `git push` and blocks the push if they fail.
const { spawnSync } = require('child_process');
const fs = require('fs');
const path = require('path');

let input = '';
process.stdin.on('data', (c) => (input += c));
process.stdin.on('end', () => {
  let payload;
  try {
    payload = JSON.parse(input);
  } catch {
    process.exit(0);
  }
  const cmd = payload.tool_input?.command ?? '';
  if (!/\bgit\b[^|;&\n]*\bpush\b/.test(cmd)) process.exit(0);

  let projectDir = process.env.CLAUDE_PROJECT_DIR || payload.cwd || process.cwd();
  // Git Bash style /c/Users/... -> C:\Users\...
  const m = /^\/([a-zA-Z])\/(.*)$/.exec(projectDir);
  if (process.platform === 'win32' && m) projectDir = `${m[1].toUpperCase()}:\\${m[2].replace(/\//g, '\\')}`;
  const env = { ...process.env };
  // Gradle needs JDK 17+. Fall back to Android Studio's bundled JDK when JAVA_HOME isn't set.
  const studioJbr = 'C:\\Program Files\\Android\\Android Studio\\jbr';
  if (!env.JAVA_HOME && fs.existsSync(studioJbr)) env.JAVA_HOME = studioJbr;

  const isWin = process.platform === 'win32';
  const gradlew = isWin ? `"${path.join(projectDir, 'gradlew.bat')}"` : './gradlew';
  const result = spawnSync(gradlew, ['test', '--console=plain'], {
    cwd: projectDir,
    env,
    shell: isWin,
    encoding: 'utf8',
    maxBuffer: 64 * 1024 * 1024,
  });

  if (result.status === 0) {
    process.stdout.write(JSON.stringify({ systemMessage: 'Tests passed, pushing.' }));
    process.exit(0);
  }

  const output = `${result.stdout ?? ''}\n${result.stderr ?? ''}${result.error ? `\n${result.error}` : ''}`;
  const tail = output
    .split(/\r?\n/)
    .filter((l) => l.trim() && !l.startsWith('> Task '))
    .slice(-60)
    .join('\n');
  process.stdout.write(JSON.stringify({
    hookSpecificOutput: {
      hookEventName: 'PreToolUse',
      permissionDecision: 'deny',
      permissionDecisionReason:
        `Push blocked: \`gradlew test\` failed (exit ${result.status}). Fix the failing tests, then push again.\n\n${tail}`,
    },
  }));
  process.exit(0);
});
