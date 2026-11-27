package org.springframework.gradle.maven;

import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.plugins.JavaPlugin;
import org.gradle.api.plugins.JavaPluginExtension;
import org.gradle.api.plugins.PluginManager;
import org.gradle.plugins.signing.Sign;

import org.springframework.util.StringUtils;

import io.spring.gradle.plugin.maven.SpringDeploymentRepositoryPublishPlugin;
import io.spring.gradle.plugin.maven.SpringMavenPublishPlugin;

public class SpringMavenPlugin implements Plugin<Project> {

	private static final String SIGNING_KEY_PROPERTY = "signingKey";

	@Override
	public void apply(Project project) {
		PluginManager pluginManager = project.getPluginManager();
		pluginManager.apply(SpringMavenPublishPlugin.class);
		pluginManager.apply(SpringDeploymentRepositoryPublishPlugin.class);

		// Skip signing when the key is blank, e.g. CI on a fork passes ORG_GRADLE_PROJECT_signingKey=""
		boolean hasSigningKey = StringUtils.hasText((String) project.findProperty(SIGNING_KEY_PROPERTY));
		project.getTasks()
			.withType(Sign.class)
			.configureEach((sign) -> sign.onlyIf("signing key is set", (task) -> hasSigningKey));

		project.getPlugins().withType(JavaPlugin.class).all((javaPlugin) -> {
			JavaPluginExtension extension = project.getExtensions().getByType(JavaPluginExtension.class);
			extension.withJavadocJar();
			extension.withSourcesJar();
		});
	}
}
