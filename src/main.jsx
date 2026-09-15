import React from "react";
import { createRoot } from "react-dom/client";
import SenhaGate from "./SenhaGate.jsx";

createRoot(document.getElementById("raiz")).render(
  <React.StrictMode>
    <SenhaGate />
  </React.StrictMode>
);

if ("serviceWorker" in navigator) {
  window.addEventListener("load", () => {
    navigator.serviceWorker.register("/sw.js").catch(() => {});
  });
}
