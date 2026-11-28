import tseslint from 'typescript-eslint'

export default [
  { ignores: ['dist/**', 'src/api-schema.ts'] },
  ...tseslint.configs.recommended,
]
