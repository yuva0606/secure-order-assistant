package com.example.order_mcp_server;

import com.example.order_mcp_server.tools.OrderTools;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class OrderMcpServerApplication {

	public static void main(String[] args) {
		SpringApplication.run(OrderMcpServerApplication.class, args);
	}

	@Bean
	ApplicationRunner inspectBeans(ApplicationContext context) {
		return args -> {
			System.out.println("ToolCallback beans:");

			context.getBeansOfType(ToolCallback.class)
					.forEach((name, bean) -> System.out.println(name));

			System.out.println("ToolCallbackProvider beans:");

			context.getBeansOfType(ToolCallbackProvider.class)
					.forEach((name, bean) -> System.out.println(name));

			System.out.println("OrderTools beans:");

			context.getBeansOfType(OrderTools.class)
					.forEach((name, bean) -> System.out.println(name));
		};
	}

}
