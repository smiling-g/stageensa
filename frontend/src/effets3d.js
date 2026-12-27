// Style 3D : les cartes s'inclinent sous la souris, avec un reflet de lumière qui suit le pointeur.
// Un seul écouteur pour tout le site (délégation) : aucune page n'a besoin d'être modifiée.
// Désactivé sur écran tactile et si l'utilisateur a demandé moins d'animations (accessibilité).

const CARTES = ".co-tile, .co-card:not(.co-tablecard):not(.co-sheet), .es-offre, .es-reco__item, [data-incliner]";

// Seules les petites cartes s'inclinent : une grande zone (liste, formulaire, tableau) qui pivote
// déplace les boutons sous la souris et donne l'impression que la page « glisse ».
function inclinable(el) {
  if (el.dataset.incliner) return true;
  const r = el.getBoundingClientRect();
  return r.width <= 560 && r.height <= 340 && !el.querySelector("input, select, textarea, table");
}

function remettre(el) {
  el.classList.remove("t3d-actif");
  el.style.removeProperty("--rx");
  el.style.removeProperty("--ry");
}

export function activerEffets3D() {
  if (typeof window === "undefined" || !window.matchMedia) return;
  if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;
  if (!window.matchMedia("(hover: hover) and (pointer: fine)").matches) return;

  let actif = null;
  let image = 0;
  document.addEventListener(
    "pointermove",
    (e) => {
      // Une fenêtre ouverte au-dessus d'une carte ne doit pas la faire bouger
      const carte = e.target.closest?.(".es-modal, .nis-guide") ? null : e.target.closest?.(CARTES);
      const el = carte && (carte === actif || inclinable(carte)) ? carte : null;
      if (actif && actif !== el) remettre(actif);
      actif = el;
      if (!el) return;
      cancelAnimationFrame(image);
      image = requestAnimationFrame(() => {
        const r = el.getBoundingClientRect();
        const x = (e.clientX - r.left) / r.width;
        const y = (e.clientY - r.top) / r.height;
        // Les grandes cartes s'inclinent moins, pour rester lisibles
        const max = el.dataset.incliner === "doux" ? 2 : r.width > 560 ? 2.5 : r.width > 360 ? 5 : 8;
        el.style.setProperty("--rx", `${((0.5 - y) * max).toFixed(2)}deg`);
        el.style.setProperty("--ry", `${((x - 0.5) * max).toFixed(2)}deg`);
        el.style.setProperty("--gx", `${(x * 100).toFixed(1)}%`);
        el.style.setProperty("--gy", `${(y * 100).toFixed(1)}%`);
        el.classList.add("t3d-actif");
      });
    },
    { passive: true },
  );
  document.addEventListener("pointerleave", () => actif && (remettre(actif), (actif = null)));

  // Parallaxe : l'image d'un bloc [data-parallaxe] glisse et pivote à l'opposé de la souris (effet de profondeur)
  document.addEventListener(
    "pointermove",
    (e) => {
      const bloc = e.target.closest?.("[data-parallaxe]");
      document.querySelectorAll("[data-parallaxe].px-actif").forEach((b) => b !== bloc && b.classList.remove("px-actif"));
      if (!bloc) return;
      const r = bloc.getBoundingClientRect();
      bloc.style.setProperty("--px", (((e.clientX - r.left) / r.width) * 2 - 1).toFixed(3));
      bloc.style.setProperty("--py", (((e.clientY - r.top) / r.height) * 2 - 1).toFixed(3));
      bloc.classList.add("px-actif");
    },
    { passive: true },
  );
}
