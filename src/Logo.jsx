import React from "react";

/* ------------------------------------------------------------------
 * Logo do painel — a estrela élfica (heptagrama {7/3}) dentro de um
 * círculo, no teal da marca. Desenhada em traço único, escalável, e
 * herda a cor via `currentColor` (o wrapper define o teal por padrão).
 * ------------------------------------------------------------------ */

/* Vértices do heptagrama {7/3} — 7 pontas ligadas de 3 em 3, começando
 * no topo. Raio da estrela 34, do círculo 45, num viewBox 100×100. */
const ESTRELA = "M50 16 L64.75 80.63 L23.42 28.8 L83.15 57.57 L16.85 57.57 L76.58 28.8 L35.25 80.63 Z";

export default function Logo({ size = 28, cor = "#1FB6B6", strokeWidth = 3.1, className, style }) {
  return (
    <svg
      width={size} height={size} viewBox="0 0 100 100"
      className={className}
      style={{ color: cor, display: "block", ...style }}
      role="img" aria-label="Painel Pessoal"
      fill="none" stroke="currentColor"
      strokeWidth={strokeWidth} strokeLinejoin="round" strokeLinecap="round"
    >
      <circle cx="50" cy="50" r="45" />
      <path d={ESTRELA} />
    </svg>
  );
}
