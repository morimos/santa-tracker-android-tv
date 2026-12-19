// SPDX-License-Identifier: Apache-2.0
// Resolve the same approved Git source for every optional asset importer, offline.
const {execFileSync} = require('node:child_process')
const path = require('node:path')

module.exports = function webSource(directory) {
  const args = ['-B', path.join(__dirname, 'web_reference.py'), 'source']
  if (directory !== undefined) args.push('--', directory)
  return JSON.parse(execFileSync('python3', args, {encoding: 'utf8', stdio: ['ignore', 'pipe', 'inherit']}))
}
