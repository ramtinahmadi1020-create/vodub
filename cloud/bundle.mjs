import { build } from 'esbuild';
import { readFile } from 'node:fs/promises';

// Adapt the pinned JOSE package for the dashboard editor without changing JWT checks.
await build({
  entryPoints: ['worker-source.mjs'], outfile: 'worker.mjs', bundle: true,
  format: 'esm', platform: 'browser', target: 'es2019', legalComments: 'eof',
  plugins: [{
    name: 'worker-dashboard-compatibility',
    setup(builder) {
      builder.onLoad({ filter: /[/\\]jose[/\\]dist[/\\]webapi[/\\](?:util[/\\](?:errors|base64url)|lib[/\\]base64|jwks[/\\]remote)\.js$/ }, async ({ path }) => {
        let code = await readFile(path, 'utf8');
        if (path.endsWith('errors.js')) {
          code = code.replace('super(message, options);', 'super(message);\n        if (options && "cause" in options) Object.defineProperty(this, "cause", { value: options.cause, configurable: true, writable: true });')
            .replace('Error.captureStackTrace?.(this, this.constructor);', '')
            .replaceAll('super(message, { cause: { claim, reason, payload } });', 'super(message);\n        Object.defineProperty(this, "cause", { value: { claim, reason, payload }, configurable: true, writable: true });');
        } else if (path.endsWith('base64url.js') || path.endsWith('base64.js')) {
          code = code.replace(/    if \(Uint8Array\.fromBase64\) \{[\s\S]*?\n    \}\n/, '');
        } else {
          // This output is exclusively deployed to Cloudflare Workers.
          code = code.replace(/function isCloudflareWorkers\(\) \{[\s\S]*?\n\}/, 'function isCloudflareWorkers() { return true; }');
        }
        return { contents: code, loader: 'js' };
      });
    },
  }],
});
