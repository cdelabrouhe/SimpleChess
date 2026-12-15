# Relais SimpleChess

Petit serveur du mode en ligne : un Worker Cloudflare et une salle (Durable Object) par partie.
Il met deux joueurs en relation, vérifie à qui est le trait, garde la liste des coups et tient la
pendule. Il **ne connaît pas les règles des échecs** : chaque application vérifie la légalité des
coups reçus et reconnaît elle-même la fin de partie.

Il n'enregistre ni nom ni compte : seulement la partie et deux jetons aléatoires.

## Commandes

Node.js 22.19 ou plus récent. Aucun compte Cloudflare n'est nécessaire, sauf pour `deploy`.

| Commande | Effet |
|---|---|
| `npm install` | Installe les outils de développement |
| `npm test` | Lance les tests dans le moteur local de Cloudflare |
| `npm run typecheck` | Vérifie les types |
| `npm run dev` | Relais local sur `http://127.0.0.1:8787` (`http://10.0.2.2:8787` depuis l'émulateur Android) |
| `npm run dev -- --ip 0.0.0.0` | Idem, accessible à un téléphone du même réseau |
| `npm run deploy` | Met en ligne (après `npx wrangler login`) |

L'application lit l'adresse du relais dans `gradle.properties` : `simplechess.relayUrl` pour les
builds release (en `https://`, obligatoire) et `simplechess.relayUrl.debug` pour les builds debug. Pour
un téléphone du même réseau :
`./gradlew installDebug -Psimplechess.relayUrl.debug=http://<adresse du PC>:8787`.

## Mettre en ligne

À faire une fois, avec un compte Cloudflare :

1. Dans `server/` : `npm install`, puis `npx wrangler login` (ouvre le navigateur).
2. `npm run deploy` : affiche l'adresse `https://…` du relais.
3. Dans `gradle.properties`, à la racine du projet, mettre cette adresse, sans barre finale, à la
   ligne `simplechess.relayUrl=`. Tant qu'elle est vide, le mode « En ligne » est masqué en release.
4. Construire l'application en release, la signer et l'installer sur deux téléphones, dont un en 4G/5G, puis
   jouer une partie : code d'invitation, coupure du réseau, reprise, revanche.

Pour essayer le relais en ligne avec un build debug :
`./gradlew installDebug -Psimplechess.relayUrl.debug=https://<adresse du relais>`.

Après une modification du relais, relancer `npm test` puis `npm run deploy` suffit : l'adresse ne
change pas.

## Organisation

- `src/game.ts` : logique d'une partie (places, coups, pendule, fins), sans dépendance à Cloudflare.
- `src/index.ts` : routes HTTP, connexions, stockage et alarmes.

## Protocole (v1)

Chaque joueur tire au hasard un **jeton secret** de 22 à 64 caractères (`A-Z a-z 0-9 _ -`, au moins
128 bits d'aléa), propre à la salle, et l'envoie à chaque requête :
`Authorization: Bearer <jeton>`. Il permet de retrouver sa place après une coupure : l'application
doit le conserver avec le code tant que la partie dure.

### Créer une salle

`POST /v1/games` avec `{"side": "white" | "black" | "random", "baseSeconds": 900, "incrementSeconds": 10}`.
`baseSeconds` à 0 : pas de pendule (l'incrément vaut alors 0 aussi).

Réponse `201` : `{"code": "K7M2QX"}`. Sinon `400 bad_settings`, `401 bad_token` ou
`503 no_code_available`.

### Rejoindre ou se reconnecter

WebSocket sur `GET /v1/games/<code>` (majuscules ou minuscules). Un jeton inconnu prend la place
libre ; un jeton connu retrouve la sienne. Refus : `401 bad_token`, `404 unknown_code`,
`409 game_full`.

Une nouvelle connexion d'un joueur remplace la précédente.

### Messages du relais

Après la connexion puis à chaque changement, l'état **complet** :

```json
{
  "type": "state",
  "phase": "playing",
  "game": 1,
  "you": "white",
  "opponentOnline": true,
  "baseSeconds": 900,
  "incrementSeconds": 10,
  "moves": ["e2e4", "e7e5"],
  "clock": { "whiteMs": 900000, "blackMs": 900000, "running": "white" },
  "claim": null,
  "drawOffer": null,
  "rematch": null,
  "result": null
}
```

- `phase` : `waiting` (pas encore d'adversaire), `playing`, `over`.
- `clock` : temps restant au moment de l'envoi ; `running` est le camp dont le temps s'écoule, ou
  `null`. L'application décompte à partir de la réception, sans comparer les horloges.
- `claim` : fin annoncée, pas encore confirmée (voir plus bas).
- `drawOffer`, `rematch` : camp qui propose la nulle ou la revanche.
- `result` : `{"winner": "white" | "black" | null, "reason": ...}`, où `reason` vaut `checkmate`,
  `stalemate`, `insufficient_material`, `threefold_repetition`, `fifty_moves`, `resign`, `timeout`
  ou `draw_agreement`.

Un message refusé donne `{"type": "error", "code": ...}`, suivi de l'état pour se recaler. Codes :
`bad_message`, `wrong_game`, `not_playing`, `not_over`, `not_your_turn`, `out_of_sync`,
`nothing_to_confirm`, `too_many_moves`.

### Messages de l'application

Tous portent `game`, le numéro de la partie dans la salle.

| Message | Effet |
|---|---|
| `{"type":"move","game":1,"ply":0,"uci":"e2e4"}` | Joue ; `ply` est le nombre de coups déjà joués |
| `{"type":"move",…,"end":"checkmate"}` | Joue un coup qui termine la partie |
| `{"type":"confirm","game":1}` | Confirme la fin annoncée par l'adversaire |
| `{"type":"resign","game":1}` | Abandonne |
| `{"type":"draw","game":1}` | Propose la nulle, ou accepte celle de l'adversaire |
| `{"type":"decline_draw","game":1}` | Refuse la nulle proposée |
| `{"type":"rematch","game":1}` | Propose ou accepte la revanche (couleurs inversées) |

### Règles à connaître côté application

- **Fin sur l'échiquier** : celui qui joue le dernier coup l'annonce avec `end` ; l'autre application
  vérifie et envoie `confirm` d'elle-même. La pendule est arrêtée entre-temps. Jouer un coup au lieu
  de confirmer conteste l'annonce.
- **Pendule** : elle démarre après le premier coup de chaque camp, qui est donc gratuit et sans
  incrément.
- **Temps écoulé** : le relais donne toujours un vainqueur. Si celui-ci n'a plus de quoi mater,
  l'application affiche une nulle (`hasMatingMaterial`).
- **Coup envoyé pendant une coupure** : à la reconnexion, le renvoyer seulement si
  `moves.length == ply`.
- **Nulle proposée** : elle tombe si l'adversaire la refuse ou joue.

### Fermetures et expiration

- `4001` : connexion remplacée par une plus récente ; **ne pas** se reconnecter.
- `4002` : salle expirée. Une salle est effacée sans changement pendant 24 h en attente, 7 jours en
  cours de partie, 1 h après la fin.
