# Authentication flow

Registration is followed by login. The Spring API returns bearer and refresh tokens as JSON. The access token stays in module memory. The rotating refresh token remains in tab session storage. On reload the profile request obtains a new access token. The backend does not supply a refresh cookie.

Concurrent callers share a single refresh promise. A successful rotation can retry a GET or HEAD once. A rejected write requires a deliberate resubmission. A failed refresh clears the session and protected cache. Logout posts the refresh token and clears local credentials even if the server is unavailable. Do not log request bodies or browser storage.

Project permissions derive from currentUserRole on the server membership list. Members can view, responders can triage, maintainers can configure services and owners can change membership. Server authorization remains authoritative.
