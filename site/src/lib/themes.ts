/** The app's themes, in the order its settings show them. `base` colours the browser's own bars. */
export const themes = [
  { id: 'frost', name: 'Frost', note: 'Glass, tinted by the cover', base: '#D9E7F8' },
  { id: 'night', name: 'Night', note: 'The same glass after dark', base: '#0B1220' },
  { id: 'walnut', name: 'Walnut', note: 'Dark wood and brass', base: '#2B1D14' },
  { id: 'maple', name: 'Maple', note: 'Pale wood', base: '#E6CBA0' },
  { id: 'lawn', name: 'Lawn', note: 'Freshly cut', base: '#A9D68E' },
  { id: 'pitch', name: 'Pitch', note: 'Chalk lines and all', base: '#1E5631' },
] as const;
