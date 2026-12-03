/*
 * Envoi d'une photo au serveur, partagé par la page d'accueil et la page d'envoi par lot.
 *
 * Inspiré du plugin XHRUpload d'Uppy (github.com/transloadit/uppy) : une requête par fichier,
 * XMLHttpRequest pour suivre la progression de l'envoi (fetch ne l'expose pas) et abandon d'un
 * envoi bloqué. Les contrôles faits côté client évitent des envois inutiles ; le serveur reste l'autorité.
 */
(() => {
    const DELAI_BLOCAGE_MS = 30000; // sans progression pendant ce délai, l'envoi est abandonné

    /** Jeton CSRF de la page (balises meta _csrf et _csrf_header), envoyé dans un en-tête. */
    function jetonCsrf() {
        return {
            valeur: document.querySelector('meta[name="_csrf"]').content,
            enTete: document.querySelector('meta[name="_csrf_header"]').content,
        };
    }

    /**
     * Envoie une image. Résout avec la réponse du serveur ({ id }), rejette avec une Error au message lisible.
     *
     * @param {File} fichier image choisie par l'utilisateur
     * @param {string} url adresse de publication (POST)
     * @param {(part: number) => void} [surProgression] part envoyée, entre 0 et 1
     */
    function envoyerPhoto(fichier, url, surProgression = () => {}) {
        const jeton = jetonCsrf();
        return new Promise((resoudre, rejeter) => {
            const xhr = new XMLHttpRequest();
            let minuteur;
            const surveiller = () => {
                clearTimeout(minuteur);
                minuteur = setTimeout(() => xhr.abort(), DELAI_BLOCAGE_MS);
            };

            xhr.open('POST', url);
            xhr.responseType = 'json';
            xhr.setRequestHeader('Accept', 'application/json');
            xhr.setRequestHeader(jeton.enTete, jeton.valeur);
            xhr.upload.onprogress = e => {
                if (!e.lengthComputable) {
                    surveiller();
                    return;
                }
                surProgression(e.loaded / e.total);
                // Octets tous envoyés : le serveur traite l'image, ce n'est plus un blocage réseau.
                e.loaded < e.total ? surveiller() : clearTimeout(minuteur);
            };
            xhr.onload = () => {
                clearTimeout(minuteur);
                // Une session expirée renvoie vers la page de connexion (HTML) : seul un 201 avec un id vaut succès.
                if (xhr.status === 201 && xhr.response && xhr.response.id) {
                    resoudre(xhr.response);
                } else {
                    rejeter(new Error(motif(xhr)));
                }
            };
            xhr.onerror = () => {
                clearTimeout(minuteur);
                rejeter(new Error('connexion interrompue'));
            };
            xhr.onabort = () => rejeter(new Error('envoi bloqué, abandonné'));

            const donnees = new FormData();
            donnees.append('image', fichier);
            surveiller();
            xhr.send(donnees);
        });
    }

    function motif(xhr) {
        if (xhr.response && xhr.response.erreur) {
            return xhr.response.erreur;
        }
        switch (xhr.status) {
            case 413: return 'le fichier dépasse la taille maximale autorisée';
            case 200: case 401: case 403: return 'session expirée, reconnectez-vous puis réessayez';
            default: return `erreur du serveur (${xhr.status})`;
        }
    }

    window.envoyerPhoto = envoyerPhoto;
})();
