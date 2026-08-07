package com.trycore.evmtracker.config;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.trycore.evmtracker.entity.Activity;
import com.trycore.evmtracker.entity.Project;
import com.trycore.evmtracker.entity.User;
import com.trycore.evmtracker.repository.ProjectRepository;
import com.trycore.evmtracker.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Seeds the demo dataset owned by the ADMIN account.
 *
 * This replaces the previous data.sql: the owner foreign key forces the users to exist first,
 * and Spring's SQL initialisation runs before any ApplicationRunner, so the ordering could not
 * be expressed in plain SQL. Skipped entirely when the database already holds projects.
 */
@Slf4j
@Component
@Order(DemoDataInitializer.INITIALIZER_ORDER)
@ConditionalOnProperty(name = "evm.demo-data.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
public class DemoDataInitializer implements ApplicationRunner {

    static final int INITIALIZER_ORDER = DefaultUserInitializer.INITIALIZER_ORDER + 10;

    private static final String MISSING_ADMIN_MESSAGE =
            "Default ADMIN account not found; demo data cannot be assigned to an owner";

    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final DefaultUsersProperties defaultUsersProperties;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (projectRepository.count() > 0) {
            return;
        }

        String adminUsername = defaultUsersProperties.getAdmin().getUsername();
        User admin = userRepository.findByUsernameIgnoreCase(adminUsername)
                .orElseThrow(() -> new IllegalStateException(MISSING_ADMIN_MESSAGE));

        // Nullable on purpose: the dataset must still seed if the GESTOR account is absent.
        User collaborator = userRepository
                .findByUsernameIgnoreCase(defaultUsersProperties.getGestor().getUsername())
                .orElse(null);

        seedProjects(admin, collaborator);
        log.info("Seeded demo projects owned by '{}'", adminUsername);
    }

    private void seedProjects(User owner, User collaborator) {
        // Over budget and behind schedule.
        save(owner, "Migración del core bancario",
                "Traslado de la plataforma core heredada a una arquitectura cloud-native",
                activity("Análisis del modelo de datos heredado", "120000.00", "60.00", "45.00", "62000.00"),
                activity("Scripts de migración de datos", "80000.00", "50.00", "40.00", "38000.00"),
                activity("Pruebas de regresión del core", "45000.00", "80.00", "80.00", "41000.00"));

        // Under budget and ahead of schedule. One activity is handed to the GESTOR so the
        // collaborator case is visible right after `docker compose up`: they will see this
        // project in read-only mode with a single activity, not the other one.
        save(owner, "Portal de clientes",
                "Nuevo portal de autogestión para clientes de banca personal",
                assignTo(collaborator,
                        activity("Diseño de la experiencia de usuario", "60000.00", "40.00", "55.00", "30000.00")),
                activity("Integración con el bus de servicios", "45000.00", "70.00", "75.00", "31000.00"));

        // Mixed, including an activity sitting exactly on 1.00 / 1.00.
        save(owner, "Automatización de reportes regulatorios",
                "Generación automática de los reportes exigidos por el regulador",
                activity("Catálogo de reportes exigidos", "30000.00", "100.00", "100.00", "28000.00"),
                assignTo(collaborator,
                        activity("Motor de generación automática", "50000.00", "30.00", "10.00", "12000.00")),
                activity("Certificación ante el regulador", "25000.00", "20.00", "20.00", "5000.00"));

        // The two undefined-division cases: progress with no cost, and cost with no progress.
        save(owner, "App móvil de pagos",
                "Aplicación de pagos con QR y transferencias inmediatas",
                activity("Prototipo de pagos con QR", "90000.00", "25.00", "30.00", "0.00"),
                activity("Certificación PCI del proveedor", "40000.00", "10.00", "0.00", "3500.00"));

        // Left empty on purpose: every consolidated index falls back to the neutral 1.00.
        save(owner, "Modernización del datawarehouse",
                "Rediseño del modelo analítico y migración del ETL");
    }

    private void save(User owner, String name, String description, Activity... activities) {
        Project project = Project.builder().name(name).description(description).owner(owner).build();
        List.of(activities).forEach(project::addActivity);
        projectRepository.save(project);
    }

    /** Tolerates a missing collaborator so the dataset never depends on the GESTOR account. */
    private Activity assignTo(User assignee, Activity activity) {
        activity.setAssignedTo(assignee);
        return activity;
    }

    private Activity activity(String name,
                              String budgetAtCompletion,
                              String plannedProgressPercentage,
                              String actualProgressPercentage,
                              String actualCost) {
        return Activity.builder()
                .name(name)
                .budgetAtCompletion(new BigDecimal(budgetAtCompletion))
                .plannedProgressPercentage(new BigDecimal(plannedProgressPercentage))
                .actualProgressPercentage(new BigDecimal(actualProgressPercentage))
                .actualCost(new BigDecimal(actualCost))
                .build();
    }
}
