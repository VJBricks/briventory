/*
 * The lint rules of the TypeScript sources of Briventory: the recommended rules of typescript-eslint, which include
 * the rules of ESLint that still apply to TypeScript.
 */
import {defineConfig} from 'eslint/config';
import tseslint from 'typescript-eslint';

export default defineConfig(
    {
      ignores: ['build/**', 'node_modules/**', '*.mjs']
    },
    tseslint.configs.recommended
);
