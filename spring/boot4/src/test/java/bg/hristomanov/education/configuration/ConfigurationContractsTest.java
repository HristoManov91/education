package bg.hristomanov.education.configuration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.NoUniqueBeanDefinitionException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.boot.Banner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.annotation.Order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Real container and ConfigData contracts; no DB, HTTP, instrumentation agent or mock container. */
class ConfigurationContractsTest {
    @TempDir Path configDirectory;

    @ConfigurationProperties("education.phase-y")
    public record Settings(Duration deadline, int pageSize, List<String> stages, Map<String, Integer> limits) {
        public Settings {
            if (deadline == null || deadline.isZero() || deadline.isNegative()) {
                throw new IllegalArgumentException("deadline must be positive");
            }
            if (pageSize < 1 || pageSize > 500) {
                throw new IllegalArgumentException("page size must be 1..500");
            }
            stages = List.copyOf(stages);
            limits = Map.copyOf(limits);
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(Settings.class)
    static class SettingsConfiguration {}

    private void writeConfig() throws Exception {
        Files.writeString(configDirectory.resolve("application.properties"), """
                education.phase-y.deadline=2s
                education.phase-y.page-size=30
                education.phase-y.stages[0]=authorize
                education.phase-y.stages[1]=validate
                education.phase-y.limits.read=100
                education.phase-y.limits.write=20
                """);
        Files.writeString(configDirectory.resolve("application-education-lab.properties"), """
                education.phase-y.page-size=50
                education.phase-y.stages[0]=audit
                education.phase-y.limits.write=10
                """);
    }

    private ConfigurableApplicationContext start(String... extra) {
        var args = new ArrayList<>(List.of("--spring.config.location=" + configDirectory.toUri(),
                "--spring.profiles.active=education-lab"));
        args.addAll(List.of(extra));
        return new SpringApplicationBuilder(SettingsConfiguration.class)
                .web(WebApplicationType.NONE).bannerMode(Banner.Mode.OFF)
                .registerShutdownHook(false).logStartupInfo(false)
                .run(args.toArray(String[]::new));
    }

    @Test void profileSpecificConfigOverridesScalarReplacesListAndMergesMap() throws Exception {
        writeConfig();
        try (var context = start()) {
            var settings = context.getBean(Settings.class);
            assertThat(settings.deadline()).isEqualTo(Duration.ofSeconds(2));
            assertThat(settings.pageSize()).isEqualTo(50);
            assertThat(settings.stages()).containsExactly("audit");
            assertThat(settings.limits()).containsExactlyInAnyOrderEntriesOf(Map.of("read",100,"write",10));
        }
    }

    @Test void commandLineWinsOverProfileAndBindingProducesImmutableSnapshot() throws Exception {
        writeConfig();
        try (var context = start("--education.phase-y.page-size=75",
                "--education.phase-y.deadline=250ms")) {
            var settings = context.getBean(Settings.class);
            assertThat(settings.pageSize()).isEqualTo(75);
            assertThat(settings.deadline()).isEqualTo(Duration.ofMillis(250));
            assertThatThrownBy(() -> settings.stages().add("other"))
                    .isInstanceOf(UnsupportedOperationException.class);
            assertThatThrownBy(() -> settings.limits().put("write",99))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Test void invalidEffectiveConfigurationFailsBeforeServingRequests() throws Exception {
        writeConfig();
        assertThatThrownBy(() -> {
            try (var ignored = start("--education.phase-y.page-size=0")) {
                throw new AssertionError("Invalid configuration unexpectedly started");
            }
        }).hasRootCauseInstanceOf(IllegalArgumentException.class)
                .hasStackTraceContaining("page size must be 1..500");
    }

    interface Stage { String id(); }
    record Pipeline(List<Stage> all, Map<String, Stage> byName, List<Stage> writers, Stage preferred, Stage alias) {}

    @Configuration(proxyBeanMethods = false)
    static class PipelineConfiguration {
        @Bean(name = {"reportStage", "legacyReportStage"}) @Order(30)
        Stage reportStage() { return () -> "report"; }

        @Bean @Order(20) @Qualifier("write")
        Stage auditStage() { return () -> "audit"; }

        @Bean @Primary @Order(10) @Qualifier("write")
        Stage validateStage() { return () -> "validate"; }

        @Bean
        Pipeline pipeline(List<Stage> all, Map<String, Stage> byName,
                          @Qualifier("write") List<Stage> writers, Stage preferred,
                          @Qualifier("legacyReportStage") Stage alias) {
            return new Pipeline(List.copyOf(all), Map.copyOf(byName), List.copyOf(writers), preferred, alias);
        }
    }

    @Test void orderedCollectionContainsAllCandidatesWhilePrimarySelectsOneAndQualifierFilters() {
        new ApplicationContextRunner().withUserConfiguration(PipelineConfiguration.class).run(context -> {
            var pipeline = context.getBean(Pipeline.class);
            assertThat(pipeline.all()).extracting(Stage::id).containsExactly("validate","audit","report");
            assertThat(pipeline.writers()).extracting(Stage::id).containsExactly("validate","audit");
            assertThat(pipeline.preferred().id()).isEqualTo("validate");
        });
    }

    @Test void aliasRefersToSameSingletonAndDoesNotDuplicateCollectionCandidates() {
        new ApplicationContextRunner().withUserConfiguration(PipelineConfiguration.class).run(context -> {
            var pipeline = context.getBean(Pipeline.class);
            assertThat(context.getBean("legacyReportStage")).isSameAs(context.getBean("reportStage"));
            assertThat(pipeline.alias()).isSameAs(context.getBean("reportStage"));
            assertThat(pipeline.byName()).containsOnlyKeys("reportStage","auditStage","validateStage");
            assertThat(pipeline.all()).hasSize(3);
        });
    }

    record Consumer(Stage stage) {}

    @Configuration(proxyBeanMethods = false)
    static class AmbiguousConfiguration {
        @Bean Stage first() { return () -> "first"; }
        @Bean Stage second() { return () -> "second"; }
        @Bean Consumer consumer(Stage dependency) { return new Consumer(dependency); }
    }

    @Test void ambiguousRequiredSingleDependencyFailsInsteadOfPickingArbitraryCandidate() {
        new ApplicationContextRunner().withUserConfiguration(AmbiguousConfiguration.class).run(context -> {
            assertThat(context.getStartupFailure()).hasRootCauseInstanceOf(NoUniqueBeanDefinitionException.class);
        });
    }

    record OptionalPipeline(List<Stage> stages) {}

    @Configuration(proxyBeanMethods = false)
    static class OptionalConfiguration {
        @Bean OptionalPipeline optionalPipeline(ObjectProvider<Stage> provider) {
            return new OptionalPipeline(provider.orderedStream().toList());
        }
    }

    @Test void explicitOptionalExtensionPointCanHaveNoImplementations() {
        new ApplicationContextRunner().withUserConfiguration(OptionalConfiguration.class).run(context -> {
            assertThat(context.getBean(OptionalPipeline.class).stages()).isEmpty();
        });
    }

    @Test void aliasCannotShadowAnotherDefinitionWhenOverridingIsDisabled() {
        var factory = new DefaultListableBeanFactory();
        factory.setAllowBeanDefinitionOverriding(false);
        factory.registerBeanDefinition("legacy",new RootBeanDefinition(Resource.class));
        factory.registerBeanDefinition("current",new RootBeanDefinition(Resource.class));
        assertThatThrownBy(() -> factory.registerAlias("current","legacy"))
                .isInstanceOf(IllegalStateException.class);
        assertThat(factory.containsBeanDefinition("legacy")).isTrue();
        assertThat(factory.getBean("legacy")).isNotSameAs(factory.getBean("current"));
        factory.destroySingletons();
    }

    static class Resource {}
    record Client(Resource resource) {}

    @Configuration
    static class FullConfiguration {
        @Bean Resource resource() { return new Resource(); }
        @Bean Client client() { return new Client(resource()); }
    }

    @Configuration(proxyBeanMethods = false)
    static class LiteBadConfiguration {
        @Bean Resource resource() { return new Resource(); }
        @Bean Client client() { return new Client(resource()); }
    }

    @Configuration(proxyBeanMethods = false)
    static class LiteGoodConfiguration {
        @Bean Resource resource() { return new Resource(); }
        @Bean Client client(Resource resource) { return new Client(resource); }
    }

    @Test void fullConfigurationInterceptsInterBeanCallButLiteModeDoesNot() {
        new ApplicationContextRunner().withUserConfiguration(FullConfiguration.class).run(context ->
                assertThat(context.getBean(Client.class).resource()).isSameAs(context.getBean(Resource.class)));
        new ApplicationContextRunner().withUserConfiguration(LiteBadConfiguration.class).run(context ->
                assertThat(context.getBean(Client.class).resource()).isNotSameAs(context.getBean(Resource.class)));
    }

    @Test void liteConfigurationWithMethodParameterUsesContainerManagedResource() {
        new ApplicationContextRunner().withUserConfiguration(LiteGoodConfiguration.class).run(context ->
                assertThat(context.getBean(Client.class).resource()).isSameAs(context.getBean(Resource.class)));
    }
}
