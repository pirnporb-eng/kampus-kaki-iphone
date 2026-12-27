// Safari can turn the numbers 0 and 1 into NaN when JavaScript ends with a call into WebAssembly.
// Then Compose draws nothing and the page stays white (WebKit bug 329421, Compose issue CMP-10986).
// A call inside "try" is not the last step of the function, so Safari passes the numbers correctly.
// Remove this file and webpack.config.d/skiko-no-tail-call.js when Safari has the fix.
const wrapper = /\(\.\.\.a\) => (\(\w+ = loadedWasm\._\["\w+"\]\)\(\.\.\.a\))/g;

module.exports = function (source) {
  let count = 0;
  const result = source.replace(wrapper, (_, call) => {
    count++;
    return `(...a) => { try { return ${call} } catch (e) { throw e } }`;
  });
  if (count === 0) throw new Error('skiko.mjs has changed: check if the Safari workaround is still needed');
  return result;
};
