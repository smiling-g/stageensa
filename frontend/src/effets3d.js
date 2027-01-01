// Image de la connexion et de l'inscription : elle glisse doucement à l'opposé de la souris (effet de profondeur).
// Désactivé sur écran tactile et si l'utilisateur a demandé moins d'animations (accessibilité).

export function activerEffets3D() {
  if (typeof window === "undefined" || !window.matchMedia) return;
  if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;
  if (!window.matchMedia("(hover: hover) and (pointer: fine)").matches) return;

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
