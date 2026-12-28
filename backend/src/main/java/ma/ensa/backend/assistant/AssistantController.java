package ma.ensa.backend.assistant;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ma.ensa.backend.assistant.dto.AssistantRequest;
import ma.ensa.backend.assistant.dto.AssistantResponse;

/** Ajout hors cahier des charges : questions à Nis, l'assistant du site (tous les rôles connectés). */
@RestController
@RequestMapping("/api/assistant")
public class AssistantController {

    private final AssistantService service;

    public AssistantController(AssistantService service) {
        this.service = service;
    }

    /** Nis répond-il aux questions, et avec quel service d'IA ? (service vide : réponses sans IA) */
    @GetMapping("/etat")
    public Map<String, Object> etat() {
        return Map.of("disponible", service.active(), "service", service.serviceIa());
    }

    @PostMapping
    public AssistantResponse demander(@RequestBody AssistantRequest req) {
        return service.repondre(req);
    }
}
