// « Nis », le guide 3D de NIStage ENSAKH (personnage original, dessiné avec three.js).
// Un petit robot diplômé aux couleurs de l'ENSA : il flotte, cligne des yeux, suit la souris du regard
// et fait des gestes : salut, joie, reflexion, au-revoir. Cliquer dessus le rend joyeux.
// Humeur « triste » (page introuvable) : tête baissée, bouche à l'envers et petite larme.
import { useEffect, useImperativeHandle, useRef } from "react";
import * as THREE from "three";
import logoUrl from "../pages/home/logo.png";
import "./Nis.css";

const ROUGE = 0xb91f1f;
const OR = 0xf3c97a;
const DUREES = { salut: 2.6, joie: 1.7, reflexion: 3.2, "au-revoir": 3.4 };

const lisser = (x) => x * x * (3 - 2 * x); // courbe douce entre 0 et 1
const borne = (x, a = 0, b = 1) => Math.min(b, Math.max(a, x));
// montée, maintien, descente d'un geste (0 -> 1 -> 0)
const enveloppe = (d, duree, entree = 0.35, sortie = 0.45) =>
  lisser(borne(d / entree)) * lisser(borne((duree - d) / sortie));

function ombreTexture() {
  const c = document.createElement("canvas");
  c.width = c.height = 128;
  const g = c.getContext("2d");
  const r = g.createRadialGradient(64, 64, 0, 64, 64, 64);
  r.addColorStop(0, "rgba(40,4,8,0.75)");
  r.addColorStop(1, "rgba(40,4,8,0)");
  g.fillStyle = r;
  g.fillRect(0, 0, 128, 128);
  return new THREE.CanvasTexture(c);
}

function construireNis() {
  const p = {};
  const blanc = new THREE.MeshPhysicalMaterial({ color: 0xfffaf7, roughness: 0.32, clearcoat: 0.9, clearcoatRoughness: 0.18 });
  const rouge = new THREE.MeshPhysicalMaterial({ color: ROUGE, roughness: 0.38, clearcoat: 0.6, clearcoatRoughness: 0.25 });
  const rougeSombre = new THREE.MeshPhysicalMaterial({ color: 0x8d1418, roughness: 0.45, clearcoat: 0.4 });
  const ecran = new THREE.MeshPhysicalMaterial({ color: 0x1c0a0e, roughness: 0.12, metalness: 0.2, clearcoat: 1, clearcoatRoughness: 0.05 });
  const lumiere = new THREE.MeshBasicMaterial({ color: 0xffe9b8 });
  const or = new THREE.MeshPhysicalMaterial({ color: OR, roughness: 0.3, metalness: 0.6 });

  const racine = new THREE.Group();
  const corps = new THREE.Group();
  racine.add(corps);
  p.racine = racine;
  p.corps = corps;

  // Torse et écharpe
  const torse = new THREE.Mesh(new THREE.CapsuleGeometry(0.5, 0.34, 10, 28), blanc);
  torse.scale.set(1, 1, 0.9);
  corps.add(torse);
  const echarpe = new THREE.Mesh(new THREE.TorusGeometry(0.4, 0.09, 14, 36), rouge);
  echarpe.rotation.x = Math.PI / 2;
  echarpe.position.y = 0.46;
  corps.add(echarpe);

  // Badge NIStage sur la poitrine
  const disque = new THREE.Mesh(new THREE.CircleGeometry(0.2, 40), new THREE.MeshPhysicalMaterial({ color: 0xffffff, roughness: 0.2, clearcoat: 1 }));
  disque.position.set(0, 0.04, 0.452);
  corps.add(disque);
  const texture = new THREE.TextureLoader().load(logoUrl);
  texture.colorSpace = THREE.SRGBColorSpace;
  const logo = new THREE.Mesh(new THREE.PlaneGeometry(0.2, 0.263), new THREE.MeshBasicMaterial({ map: texture, transparent: true }));
  logo.position.set(0, 0.04, 0.458);
  corps.add(logo);
  const anneau = new THREE.Mesh(new THREE.TorusGeometry(0.2, 0.018, 10, 40), or);
  anneau.position.set(0, 0.04, 0.452);
  corps.add(anneau);

  // Bras (pivot à l'épaule) et mains
  const bras = (cote) => {
    const pivot = new THREE.Group();
    pivot.position.set(0.5 * cote, 0.28, 0);
    const b = new THREE.Mesh(new THREE.CapsuleGeometry(0.1, 0.3, 8, 16), blanc);
    b.position.y = -0.24;
    const main = new THREE.Mesh(new THREE.SphereGeometry(0.13, 24, 18), rouge);
    main.position.y = -0.5;
    pivot.add(b, main);
    corps.add(pivot);
    return pivot;
  };
  p.brasD = bras(1);
  p.brasG = bras(-1);

  // Tête
  const tete = new THREE.Group();
  tete.position.y = 0.99;
  corps.add(tete);
  p.tete = tete;
  const crane = new THREE.Mesh(new THREE.SphereGeometry(0.62, 48, 36), blanc);
  crane.scale.set(1.08, 0.95, 1);
  tete.add(crane);
  const visiere = new THREE.Mesh(
    new THREE.SphereGeometry(0.632, 48, 36, Math.PI / 2 - Math.PI * 0.37, Math.PI * 0.74, Math.PI * 0.29, Math.PI * 0.43),
    ecran,
  );
  visiere.scale.set(1.08, 0.95, 1);
  tete.add(visiere);
  for (const cote of [1, -1]) {
    const oreille = new THREE.Mesh(new THREE.CylinderGeometry(0.13, 0.13, 0.1, 28), rouge);
    oreille.rotation.z = Math.PI / 2;
    oreille.position.set(0.66 * cote, 0.0, 0);
    const voyant = new THREE.Mesh(new THREE.CylinderGeometry(0.06, 0.06, 0.03, 20), or);
    voyant.rotation.z = Math.PI / 2;
    voyant.position.set(0.72 * cote, 0.0, 0);
    tete.add(oreille, voyant);
  }

  // Yeux lumineux et sourire (sur la visière)
  const yeux = new THREE.Group();
  for (const cote of [1, -1]) {
    const oeil = new THREE.Mesh(new THREE.CapsuleGeometry(0.065, 0.09, 6, 14), lumiere);
    oeil.position.set(0.2 * cote, 0.07, 0.585);
    oeil.rotation.y = 0.33 * cote;
    oeil.userData.cote = cote;
    yeux.add(oeil);
  }
  tete.add(yeux);
  p.yeux = yeux;
  const sourire = new THREE.Mesh(new THREE.TorusGeometry(0.1, 0.022, 8, 28, Math.PI), lumiere);
  sourire.rotation.z = Math.PI;
  sourire.position.set(0, -0.13, 0.6);
  tete.add(sourire);
  p.sourire = sourire;

  // Larme (visible seulement quand Nis est triste)
  const larme = new THREE.Mesh(new THREE.SphereGeometry(0.045, 18, 14), new THREE.MeshBasicMaterial({ color: 0x8fd3ff, transparent: true }));
  larme.visible = false;
  tete.add(larme);
  p.larme = larme;

  // Toque de diplômé avec pompon doré
  const chapeau = new THREE.Group();
  chapeau.position.set(0, 0.5, -0.02);
  chapeau.rotation.set(-0.08, 0, -0.1);
  tete.add(chapeau);
  const calotte = new THREE.Mesh(new THREE.CylinderGeometry(0.4, 0.46, 0.2, 36), rougeSombre);
  const plateau = new THREE.Mesh(new THREE.BoxGeometry(1.12, 0.06, 1.12), rouge);
  plateau.position.y = 0.12;
  plateau.rotation.y = Math.PI / 4;
  const bouton = new THREE.Mesh(new THREE.SphereGeometry(0.05, 16, 12), or);
  bouton.position.y = 0.16;
  const cordon = new THREE.Mesh(new THREE.CylinderGeometry(0.014, 0.014, 0.5, 8), or);
  cordon.rotation.z = Math.PI / 2;
  cordon.position.set(0.25, 0.16, 0);
  chapeau.add(calotte, plateau, bouton, cordon);
  const pompon = new THREE.Group();
  pompon.position.set(0.5, 0.15, 0);
  const fil = new THREE.Mesh(new THREE.CylinderGeometry(0.014, 0.014, 0.28, 8), or);
  fil.position.y = -0.14;
  const houppe = new THREE.Mesh(new THREE.ConeGeometry(0.06, 0.16, 16), or);
  houppe.position.y = -0.33;
  pompon.add(fil, houppe);
  chapeau.add(pompon);
  p.pompon = pompon;

  // Ombre au sol
  const ombre = new THREE.Mesh(
    new THREE.PlaneGeometry(1.5, 1.5),
    new THREE.MeshBasicMaterial({ map: ombreTexture(), transparent: true, depthWrite: false }),
  );
  ombre.rotation.x = -Math.PI / 2;
  ombre.position.y = -0.98;
  racine.add(ombre);
  p.ombre = ombre;
  return p;
}

/**
 * Nis en 3D. Props : taille (px, hauteur), className. Par ref : jouer("salut" | "joie" | "reflexion" | "au-revoir").
 */
export default function Avatar3D({ ref, className = "", titre = "Nis, le guide de NIStage", onClick, gesteInitial, humeur }) {
  const boite = useRef(null);
  const commandes = useRef({ jouer: () => {} });
  const gesteDepart = useRef(gesteInitial);
  const humeurDepart = useRef(humeur);

  useImperativeHandle(ref, () => ({ jouer: (nom) => commandes.current.jouer(nom) }), []);

  useEffect(() => {
    const conteneur = boite.current;
    if (!conteneur) return undefined;
    const calme = window.matchMedia?.("(prefers-reduced-motion: reduce)").matches;

    const renderer = new THREE.WebGLRenderer({ antialias: true, alpha: true });
    renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
    renderer.outputColorSpace = THREE.SRGBColorSpace;
    renderer.toneMapping = THREE.ACESFilmicToneMapping;
    renderer.toneMappingExposure = 1.05;
    conteneur.appendChild(renderer.domElement);

    const scene = new THREE.Scene();
    const camera = new THREE.PerspectiveCamera(30, 1, 0.1, 50);
    camera.position.set(0, 0.62, 6.1);
    camera.lookAt(0, 0.5, 0);

    scene.add(new THREE.HemisphereLight(0xfff4ee, 0x5f0d14, 1.6));
    const cle = new THREE.DirectionalLight(0xffffff, 2.4);
    cle.position.set(2.5, 4, 4);
    scene.add(cle);
    const contre = new THREE.DirectionalLight(0xff6b6b, 2.2);
    contre.position.set(-3, 2, -3);
    scene.add(contre);

    const nis = construireNis();
    scene.add(nis.racine);

    const cmd = commandes.current;
    const etat = { chagrin: humeurDepart.current === "triste" ? 1 : 0, geste: null, debut: 0, cx: 0, cy: 0, rx: 0, ry: 0, clin: -1, prochainClin: 1.5 };
    const maintenant = () => performance.now() / 1000;
    cmd.jouer = (nom) => {
      etat.geste = DUREES[nom] ? nom : null;
      etat.debut = maintenant();
    };

    if (gesteDepart.current) setTimeout(() => cmd.jouer(gesteDepart.current), 300);

    const taille = () => {
      const { width, height } = conteneur.getBoundingClientRect();
      if (!width || !height) return;
      renderer.setSize(width, height, false);
      camera.aspect = width / height;
      camera.updateProjectionMatrix();
    };
    const observateur = new ResizeObserver(taille);
    observateur.observe(conteneur);
    taille();

    // Le regard suit la souris, où qu'elle soit sur la page
    const suivre = (e) => {
      const r = conteneur.getBoundingClientRect();
      etat.cx = borne((e.clientX - (r.left + r.width / 2)) / (window.innerWidth / 2), -1, 1);
      etat.cy = borne((e.clientY - (r.top + r.height * 0.35)) / (window.innerHeight / 2), -1, 1);
    };
    window.addEventListener("pointermove", suivre, { passive: true });

    let image = 0;
    const amplitude = calme ? 0.3 : 1;
    const boucle = () => {
      image = requestAnimationFrame(boucle);
      if (document.hidden) return;
      const t = maintenant();
      const { corps, tete, brasD, brasG, yeux, sourire, pompon, ombre, racine, larme } = nis;

      // Repos : flottement, balancement des bras et du pompon
      const flotte = Math.sin(t * 2) * 0.06 * amplitude;
      corps.position.y = flotte;
      corps.rotation.set(0, 0, Math.sin(t * 1.3) * 0.025 * amplitude);
      racine.rotation.y = 0;
      brasD.rotation.set(0, 0, 0.22 + Math.sin(t * 2 + 1) * 0.05);
      brasG.rotation.set(0, 0, -0.22 - Math.sin(t * 2) * 0.05);
      pompon.rotation.set(Math.sin(t * 1.7) * 0.12, 0, Math.sin(t * 2.3) * 0.18);
      sourire.scale.set(1, 1, 1);
      yeux.position.set(0, 0, 0);

      // Regard lissé vers la souris
      etat.rx += (etat.cx - etat.rx) * 0.07;
      etat.ry += (etat.cy - etat.ry) * 0.07;
      tete.rotation.set(etat.ry * 0.28, etat.rx * 0.55, -etat.rx * 0.06);
      corps.rotation.y = etat.rx * 0.18;

      // Clignement des yeux
      if (t > etat.prochainClin) {
        etat.clin = t;
        etat.prochainClin = t + 2.2 + Math.random() * 3;
      }
      const c = t - etat.clin;
      yeux.scale.y = c >= 0 && c < 0.16 ? Math.max(0.08, Math.abs(c - 0.08) / 0.08) : 1;

      // Gestes
      const d = t - etat.debut;
      const duree = DUREES[etat.geste];
      if (duree && d > duree) etat.geste = null;
      if (etat.geste === "salut") {
        const k = enveloppe(d, duree);
        // bras levé sur le côté (et un peu en avant) pour que la main reste visible à côté de la tête
        brasD.rotation.z = 0.22 + k * (1.72 + Math.sin(d * 13) * 0.3);
        brasD.rotation.x = -k * 0.35;
        tete.rotation.z += k * 0.12;
        sourire.scale.set(1 + k * 0.3, 1 + k * 0.45, 1);
      } else if (etat.geste === "joie") {
        const k = enveloppe(d, duree, 0.2, 0.3);
        const saut = d < 1.1 ? Math.sin((Math.PI * d) / 1.1) : 0;
        corps.position.y += saut * 0.45 * amplitude;
        racine.rotation.y = calme ? 0 : lisser(borne(d / 1.2)) * Math.PI * 2;
        brasD.rotation.z = 0.22 + k * 1.95;
        brasG.rotation.z = -0.22 - k * 1.95;
        sourire.scale.set(1 + k * 0.4, 1 + k * 0.7, 1);
      } else if (etat.geste === "reflexion") {
        const k = enveloppe(d, duree, 0.5, 0.6);
        tete.rotation.z += k * 0.22;
        tete.rotation.x -= k * 0.18;
        brasG.rotation.z = -0.22 - k * 1.25;
        brasG.rotation.x = -k * 1.25;
        yeux.position.set(k * 0.05, k * 0.05, 0);
        sourire.scale.set(1 - k * 0.45, 1 - k * 0.6, 1);
      } else if (etat.geste === "au-revoir") {
        const k = enveloppe(d, duree);
        brasD.rotation.z = 0.22 + k * (1.75 + Math.sin(d * 11) * 0.3);
        brasG.rotation.z = -0.22 - k * (1.75 + Math.sin(d * 11 + 1) * 0.3);
        brasD.rotation.x = brasG.rotation.x = -k * 0.3;
        const salut = Math.sin(borne((d - 1.6) / 1.2) * Math.PI);
        corps.rotation.x = salut * 0.32;
        sourire.scale.set(1 + k * 0.2, 1 + k * 0.3, 1);
      }

      // Humeur triste : elle s'efface pendant un geste de joie (clic sur Nis), puis revient
      if (humeurDepart.current === "triste") {
        etat.chagrin += ((etat.geste === "joie" ? 0 : 1) - etat.chagrin) * 0.12;
        const k = etat.chagrin;
        tete.rotation.x += k * 0.2;
        tete.rotation.z += k * (0.1 + Math.sin(t * 0.9) * 0.03 * amplitude);
        corps.rotation.x += k * 0.06;
        brasD.rotation.z -= k * 0.14;
        brasG.rotation.z += k * 0.14;
        yeux.children.forEach((o) => (o.rotation.z = k * 0.5 * o.userData.cote));
        yeux.scale.y *= 1 - k * 0.18;
        // la bouche passe du sourire à la moue
        sourire.rotation.z = k > 0.5 ? 0 : Math.PI;
        sourire.position.y = k > 0.5 ? -0.24 : -0.13;
        sourire.scale.y *= Math.max(0.15, Math.abs(2 * k - 1)) * (k > 0.5 ? 0.8 : 1);
        // la larme coule le long de la visière
        const chute = calme ? 0.45 : (t % 2.8) / 2.8;
        larme.visible = k > 0.5;
        larme.position.set(0.27, -0.06 - chute * 0.22, 0.585 - chute * 0.05);
        larme.scale.set(0.85, 1.25, 0.6);
        larme.material.opacity = calme ? 0.95 : borne(chute / 0.15) * borne((1 - chute) / 0.25);
      }

      // L'ombre rétrécit quand Nis s'élève
      const hauteur = corps.position.y;
      ombre.scale.setScalar(1 - hauteur * 0.6);
      ombre.material.opacity = borne(0.85 - hauteur * 1.4, 0.2, 0.9);

      renderer.render(scene, camera);
    };
    boucle();

    return () => {
      cancelAnimationFrame(image);
      observateur.disconnect();
      window.removeEventListener("pointermove", suivre);
      scene.traverse((o) => {
        o.geometry?.dispose();
        const mats = Array.isArray(o.material) ? o.material : o.material ? [o.material] : [];
        mats.forEach((m) => (m.map?.dispose(), m.dispose()));
      });
      renderer.dispose();
      renderer.domElement.remove();
      cmd.jouer = () => {};
    };
  }, []);

  return (
    <div
      ref={boite}
      className={`nis3d ${className}`}
      role="img"
      aria-label={titre}
      onClick={(e) => (commandes.current.jouer("joie"), onClick?.(e))}
    />
  );
}
