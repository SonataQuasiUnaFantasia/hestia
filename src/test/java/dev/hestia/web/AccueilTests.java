package dev.hestia.web;

import static dev.hestia.web.ImagesDeTest.jpeg;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import dev.hestia.web.entity.Photo;
import dev.hestia.web.entity.Role;
import dev.hestia.web.entity.Utilisateur;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** Page d'accueil : galerie à défilement infini, membres, menu du compte et bouton d'ajout. */
class AccueilTests extends PhotoTestBase {

	/** Identifiants des photos dans l'ordre où le HTML les affiche. */
	private static List<Long> photosAffichees(String html) {
		Matcher image = Pattern.compile("src=\"/photos/(\\d+)/image\"").matcher(html);
		List<Long> ids = new ArrayList<>();
		while (image.find()) {
			ids.add(Long.valueOf(image.group(1)));
		}
		return ids;
	}

	private String accueil(Utilisateur utilisateur, String... page) throws Exception {
		var requete = get("/").with(connecte(utilisateur));
		if (page.length > 0) {
			requete.param("page", page[0]);
		}
		return mvc.perform(requete)
				.andExpect(status().isOk())
				.andExpect(view().name("accueil"))
				.andReturn().getResponse().getContentAsString();
	}

	@Test
	void galerieDeLaPlusRecenteALaPlusAncienne() throws Exception {
		Photo premiere = publier(alice, jpeg(300, 500));
		Photo deuxieme = publier(bob, jpeg(400, 400));
		Photo troisieme = publier(alice, jpeg(500, 300));

		String html = accueil(bob);
		assertThat(photosAffichees(html))
				.containsExactly(troisieme.getId(), deuxieme.getId(), premiere.getId());
		assertThat(html).contains("alt=\"Photo publiée par Alice\"").contains("loading=\"lazy\"")
				.doesNotContain("id=\"galerie-vide\"");
	}

	@Test
	void galerieVideSansDefilementInfini() throws Exception {
		String html = accueil(alice);
		assertThat(html).contains("id=\"galerie-vide\"").contains("Aucune photo pour le moment.")
				.doesNotContain("id=\"galerie-suite\"")
				.doesNotContain("infinite-scroll-content");
	}

	@Test
	void pagesSuivantesChargeesParLeDefilementInfini() throws Exception {
		List<Long> ids = new ArrayList<>();
		for (int i = 0; i < 25; i++) {
			ids.add(publier(alice, jpeg(20, 10)).getId());
		}

		String premiere = accueil(alice);
		assertThat(photosAffichees(premiere)).hasSize(24).doesNotContain(ids.get(0));
		// Défilement infini Framework7 et lien vers la page suivante (lu par le script, repli sans JavaScript).
		assertThat(premiere).contains("infinite-scroll-content").contains("infinite-scroll-preloader")
				.contains("href=\"/?page=1\"");

		String derniere = accueil(alice, "1");
		assertThat(photosAffichees(derniere)).containsExactly(ids.get(0));
		assertThat(derniere).doesNotContain("id=\"galerie-suite\"").doesNotContain("infinite-scroll-content");

		accueil(alice, "-5");
	}

	@Test
	void membresEtBoutonDAjout() throws Exception {
		Utilisateur pirate = compte("pirate@photos.test", "<b>Pirate</b>", Role.USER);

		String html = accueil(alice);
		assertThat(html).contains("title=\"Alice\"").contains("title=\"Bob\"")
				// Les noms sont échappés et l'email des membres n'apparaît pas.
				.contains("title=\"&lt;b&gt;Pirate&lt;/b&gt;\"").doesNotContain("<b>Pirate")
				.doesNotContain(pirate.getEmail())
				.contains("fab fab-extended");
	}

	@Test
	void ajoutDePhotosDepuisLAccueil() throws Exception {
		String html = accueil(alice);
		assertThat(html)
				// Bouton flottant : repli sans JavaScript vers la page d'envoi (lien « external », hors routeur
				// Framework7) ; adresse de publication et taille maximale lues par le script d'ajout.
				.contains("<a class=\"external\" href=\"/photos/envoi\" data-url=\"/photos\"")
				.contains("data-taille-max=\"" + tailleMax.toBytes() + "\"")
				// Sélecteurs natifs : galerie (plusieurs photos) et appareil photo, formats acceptés par le serveur.
				.contains("id=\"choix-galerie\" class=\"display-none\" multiple")
				.contains("capture=\"environment\"")
				.contains("accept=\"image/jpeg,image/png,image/webp\"")
				// Jeton CSRF envoyé en en-tête par le script d'envoi partagé.
				.contains("<meta name=\"_csrf\" content=\"")
				.contains("<meta name=\"_csrf_header\" content=\"X-CSRF-TOKEN\"")
				.contains("<script src=\"/js/envoi-photo.js\"></script>")
				// Nom de l'auteur pour le texte alternatif des photos publiées depuis la page.
				.contains("data-auteur=\"Alice\"");
	}

	@Test
	void menuDuCompteSelonLeRole() throws Exception {
		String parAlice = accueil(alice);
		assertThat(parAlice).contains("href=\"/profil\"").contains("href=\"/photos\"")
				.contains("action=\"/logout\"").contains("name=\"_csrf\"")
				.doesNotContain("href=\"/admin/utilisateurs\"");

		assertThat(accueil(admin)).contains("href=\"/admin/utilisateurs\"");
	}
}
