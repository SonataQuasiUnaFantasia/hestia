package dev.hestia.web.controller;

import dev.hestia.web.entity.Utilisateur;
import dev.hestia.web.security.UtilisateurPrincipal;
import dev.hestia.web.service.PhotoService;
import dev.hestia.web.service.UtilisateurService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.util.unit.DataSize;

@Controller
public class AccueilController {

    private final UtilisateurService utilisateurService;
    private final PhotoService photoService;
    /** Taille maximale d'une image, appliquée par le script d'ajout avant l'envoi. */
    private final DataSize tailleMax;

    public AccueilController(UtilisateurService utilisateurService, PhotoService photoService,
                             @Value("${app.upload.max-file-size}") DataSize tailleMax) {
        this.utilisateurService = utilisateurService;
        this.photoService = photoService;
        this.tailleMax = tailleMax;
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    /**
     * Galerie de l'accueil. La page suivante est chargée par le défilement infini de Framework7,
     * qui relit cette même adresse avec {@code page} ; sans JavaScript, un lien y mène.
     */
    @GetMapping("/")
    public String accueil(@RequestParam(defaultValue = "0") int page,
                          @AuthenticationPrincipal UtilisateurPrincipal principal, Model model) {
        model.addAttribute("utilisateur", utilisateurService.trouver(principal.getId()));
        model.addAttribute("membres", utilisateurService.lister());
        model.addAttribute("photos", photoService.lister(principal.getId(), page));
        model.addAttribute("tailleMax", tailleMax.toBytes());
        return "accueil";
    }

    @GetMapping("/profil")
    public String profil(@AuthenticationPrincipal UtilisateurPrincipal principal, Model model) {
        Utilisateur utilisateur = utilisateurService.trouver(principal.getId());
        model.addAttribute("utilisateur", utilisateur);
        return "profil";
    }
}
