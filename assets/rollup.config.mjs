/*
 * The build of the frontend assets of Briventory: TypeScript and Sass entrypoints, and the static files of the
 * libraries the pages load directly. Everything is written to build/, which sbt serves as assets (build.sbt).
 *
 * - ts/entrypoint/**\/*.ts  -> build/js/<name>.js (ES modules; shared code in build/js/shared/)
 * - sass/entrypoint/**\/*.scss -> build/css/<name>.css (with its source map)
 * - the webfonts of Font Awesome -> build/lib/fontawesome/webfonts/
 *
 * `PROD=true` (yarn build:production) strips the `debug:` statements and minifies the scripts and the styles.
 */
import typescript from '@rollup/plugin-typescript';
import terser from '@rollup/plugin-terser';
import strip from '@rollup/plugin-strip';
import commonjs from '@rollup/plugin-commonjs';
import nodeResolve from '@rollup/plugin-node-resolve';
import path from 'node:path';
import {glob, readFile} from 'node:fs/promises';
import * as sass from 'sass';

/** True for the production build, which minifies its output. */
const isProduction = process.env.PROD === 'true';
/** True while rollup watches the sources (yarn watch). */
const isWatch = Boolean(process.env.ROLLUP_WATCH);

/**
 * Lists the files matching a glob pattern, relative to the current directory.
 *
 * @param {string} pattern the glob pattern
 * @returns {Promise<string[]>} the matching files, sorted
 */
async function files(pattern) {
  const found = [];
  for await (const file of glob(pattern)) {
    found.push(file);
  }
  return found.sort();
}

/**
 * Builds the input map of the TypeScript entrypoints: each file of the root folder (subfolders included) becomes an
 * output file of the same relative path under the destination folder.
 *
 * @param {string} root the folder of the entrypoints
 * @param {string} dest the destination folder, relative to the output directory
 * @returns {Promise<Object<string, string>>} the input map of rollup
 */
async function entrypoints(root, dest) {
  const inputMap = {};
  for (const file of await files(`${root}/**/*.ts`)) {
    const parsed = path.parse(path.relative(root, file));
    inputMap[path.join(dest, parsed.dir, parsed.name)] = file;
  }
  return inputMap;
}

/**
 * A rollup plugin compiling the Sass entrypoints of a folder into CSS files with their source maps. The partials
 * (files starting with `_`) are only included by the entrypoints. Packages are imported from node_modules
 * (e.g. `@use "bootstrap/scss/bootstrap"`).
 *
 * @param {string} root the folder of the entrypoints
 * @param {string} dest the destination folder, relative to the output directory
 * @returns the plugin
 */
function sassPlugin(root, dest) {
  return {
    name: 'sass',
    async buildStart() {
      for (const file of await files('sass/**/*.scss')) {
        this.addWatchFile(file);
      }
      const entries = (await files(`${root}/**/*.scss`)).filter(file => !path.basename(file).startsWith('_'));
      await Promise.all(entries.map(async file => {
        const parsed = path.parse(path.relative(root, file));
        const cssFile = path.join(dest, parsed.dir, `${parsed.name}.css`);
        const result = await sass.compileAsync(file, {
          style: isProduction ? 'compressed' : 'expanded',
          loadPaths: ['node_modules'],
          sourceMap: true,
          sourceMapIncludeSources: true,
          quietDeps: true,
          silenceDeprecations: ['import', 'global-builtin', 'color-functions', 'if-function']
        });
        this.emitFile({
          type: 'asset',
          fileName: cssFile,
          source: `${result.css}\n/*# sourceMappingURL=${path.basename(cssFile)}.map */\n`
        });
        this.emitFile({type: 'asset', fileName: `${cssFile}.map`, source: JSON.stringify(result.sourceMap)});
      }));
    }
  };
}

/**
 * A rollup plugin copying files of packages as they are, for the files the pages or the styles reference directly
 * (fonts, for instance): each entry maps a package folder of node_modules to a destination folder.
 *
 * @param {Array<{from: string, pattern: string, to: string}>} copies the files to copy
 * @returns the plugin
 */
function copyPlugin(copies) {
  return {
    name: 'copy',
    async buildStart() {
      for (const {from, pattern, to} of copies) {
        for (const file of await files(path.join('node_modules', from, pattern))) {
          this.emitFile({
            type: 'asset',
            fileName: path.join(to, path.relative(path.join('node_modules', from), file)),
            source: await readFile(file)
          });
        }
      }
    }
  };
}

export default {
  input: await entrypoints('ts/entrypoint', 'js'),
  output: {
    dir: 'build',
    format: 'esm',
    entryFileNames: '[name].js',
    chunkFileNames: 'js/shared/[name]-[hash].js',
    sourcemap: true
  },
  plugins: [
    typescript({noEmitOnError: !isWatch}),
    nodeResolve({browser: true}),
    commonjs(),
    sassPlugin('sass/entrypoint', 'css'),
    copyPlugin([{from: '@fortawesome/fontawesome-free', pattern: 'webfonts/*.woff2', to: 'lib/fontawesome'}]),
    isProduction && strip({include: 'ts/**/*.ts', labels: ['debug']}),
    isProduction && terser()
  ]
};
