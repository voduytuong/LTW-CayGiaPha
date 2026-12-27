import js from '@eslint/js';
import globals from 'globals';

export default [
  { ignores: ['frontend/assets/vendor/**'] },
  js.configs.recommended,
  {
    files: ['frontend/**/*.js'],
    languageOptions: { ecmaVersion: 'latest', sourceType: 'module', globals: globals.browser },
  },
];
