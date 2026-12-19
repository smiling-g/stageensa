// Service d'authentification (MODE DÉMO).
// À remplacer plus tard par un vrai appel au backend Spring Boot :
//   POST /api/auth/login  { email, password, role }  ->  { token, user }
export async function login({ role, email, password }) {
  await new Promise((resolve) => setTimeout(resolve, 900)); // simule le réseau

  if (password.length < 6) {
    throw new Error("E-mail ou mot de passe incorrect.");
  }
  return { token: "demo-token", role, email };
}