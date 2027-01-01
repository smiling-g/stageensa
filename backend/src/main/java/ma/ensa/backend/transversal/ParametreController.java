package ma.ensa.backend.transversal;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import ma.ensa.backend.compte.dto.CompteDtos.ParametreRequest;
import ma.ensa.backend.compte.dto.CompteDtos.ParametreResponse;
import ma.ensa.backend.securite.UtilisateurCourant;

/** RG46 : table de paramètres, lisible par tous les comptes connectés et modifiable par le coordinateur. */
@RestController
@RequestMapping("/api/parametres")
public class ParametreController {

    private final ParametreService parametreService;
    private final UtilisateurCourant utilisateurCourant;

    public ParametreController(ParametreService parametreService, UtilisateurCourant utilisateurCourant) {
        this.parametreService = parametreService;
        this.utilisateurCourant = utilisateurCourant;
    }

    @GetMapping
    public List<ParametreResponse> lister() {
        return parametreService.lister().stream().map(p -> new ParametreResponse(p.getCle(), p.getValeur(), ma.ensa.backend.commun.MessagesUtilisateur.sansRepere(p.getDescription()))).toList();
    }

    @PutMapping("/{cle}")
    public ParametreResponse modifier(@PathVariable String cle, @Valid @RequestBody ParametreRequest req) {
        utilisateurCourant.coordinateurGeneral();
        var p = parametreService.modifier(cle, req.valeur());
        return new ParametreResponse(p.getCle(), p.getValeur(), ma.ensa.backend.commun.MessagesUtilisateur.sansRepere(p.getDescription()));
    }
}
