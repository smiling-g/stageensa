package ma.ensa.backend.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Profil "demo" : une fois les données chargées, le programme s'arrête tout seul. */
@Component
@Profile("demo")
public class FinChargementDemo {

    @EventListener
    public void arreter(ApplicationReadyEvent e) {
        System.exit(SpringApplication.exit(e.getApplicationContext()));
    }
}
