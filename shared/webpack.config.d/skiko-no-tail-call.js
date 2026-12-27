// This file is added to webpack's settings, which are in build/wasm/packages/<name>
config.module.rules.push({
  test: /skiko\.mjs$/,
  use: [require('path').resolve(__dirname, '../../../../shared/webpack/skiko-no-tail-call.cjs')],
});
