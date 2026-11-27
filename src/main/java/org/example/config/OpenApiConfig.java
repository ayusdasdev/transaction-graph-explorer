package org.example.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Title and description shown at the top of Swagger UI (/swagger-ui.html).
 * The endpoints themselves are discovered automatically from the controllers.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI graphExplorerOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Transaction Graph Node Explorer API")
                .version("1.0")
                .description("Explore a hierarchical graph of nodes and their transactions: "
                        + "node details, level, ancestors, children, a depth-limited children tree, "
                        + "per-level totals and filtered child transactions."));
    }
}
