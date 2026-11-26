# ADR-0006: JWT RS256 mit Refresh-Token-Rotation

## Kontext
Gateway und alle Services sollen Anfragen ohne Rückfrage beim auth-service authentifizieren können. Gleichzeitig soll eine gestohlene Sitzung schnell unbrauchbar werden.

## Entscheidung
- **Access-Token:** JWT, 5 Minuten gültig, RS256-signiert. Claims: `sub`, `roles`, `email`, `iss`, `exp`. Der öffentliche Schlüssel steht unter `/api/auth/jwks`. Gateway **und** jeder Service validieren (Defense in Depth).
- **Refresh-Token:** zufällige 256 Bit, opak, nur als SHA-256-Hash gespeichert, 8 Stunden gültig, im Cookie `HttpOnly; Secure; SameSite=Strict; Path=/api/auth`.
- **Rotation:** Jede Nutzung erzeugt ein neues Token derselben Familie und markiert das alte als benutzt.
- **Reuse Detection:** Wird ein bereits benutztes Token erneut vorgelegt, sperrt der auth-service die ganze Familie.
- Das Access-Token liegt im Frontend nur im Speicher (nicht im `localStorage`).

## Konsequenzen
- Services brauchen nur den öffentlichen Schlüssel; kein Shared Secret wie bei HS256.
- Access-Tokens sind bis zum Ablauf nicht widerrufbar; daher kurze Laufzeit.
- Zwei Browser-Tabs, die gleichzeitig refreshen, können eine Reuse-Erkennung auslösen. Eine kurze Gnadenfrist wäre die Lösung; für die Demo bewusst weggelassen.
- Ohne konfigurierten Schlüssel erzeugt der auth-service beim Start ein Schlüsselpaar (nur lokal). Nach einem Neustart sind alte Tokens ungültig.

## Alternativen
- **Keycloak / Spring Authorization Server:** produktionsreif, aber für die Demo verdeckt es die Mechanik, die gezeigt werden soll.
- **Server-Sessions:** einfach, aber jeder Service müsste den Session-Store kennen.
