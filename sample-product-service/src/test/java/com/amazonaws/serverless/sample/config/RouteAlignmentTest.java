// Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
// SPDX-License-Identifier: MIT-0

package com.amazonaws.serverless.sample.config;

import com.amazonaws.serverless.proxy.model.AwsProxyRequest;
import com.amazonaws.serverless.requestdispatcher.annotation.DeleteMapping;
import com.amazonaws.serverless.requestdispatcher.annotation.FrontControllerRequestDispatcher;
import com.amazonaws.serverless.requestdispatcher.annotation.GetMapping;
import com.amazonaws.serverless.requestdispatcher.annotation.PatchMapping;
import com.amazonaws.serverless.requestdispatcher.annotation.PostMapping;
import com.amazonaws.serverless.requestdispatcher.annotation.PutMapping;
import com.amazonaws.serverless.requestdispatcher.annotation.RouteException;
import com.amazonaws.serverless.sample.controller.ProductController;
import com.amazonaws.serverless.sample.model.Product;
import com.amazonaws.serverless.sample.repository.ProductRepository;
import com.amazonaws.serverless.sample.service.ProductService;
import com.amazonaws.serverless.sample.service.S3StorageService;
import com.google.gson.Gson;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.nodes.MappingNode;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.NodeTuple;
import org.yaml.snakeyaml.nodes.ScalarNode;

import java.io.IOException;
import java.io.Reader;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Compares the API events in the SAM template (template.yaml) with the routes that the
 * controller annotations declare, in both directions, so a route added, removed, or
 * renamed on only one side fails the build.
 *
 * A route is written as "METHOD /path", for example "GET /api/products/{id}".
 */
public class RouteAlignmentTest {

    private static final Path TEMPLATE = Path.of("template.yaml");
    private static final String BASE_PATH = "/api";

    private FrontControllerRequestDispatcher dispatcher;

    @BeforeEach
    public void setUp() {
        Product product = new Product("id", "Name", "Cat", 10.0, null, null);
        ProductRepository productRepository = mock(ProductRepository.class);
        when(productRepository.findAll()).thenReturn(List.of());
        when(productRepository.findById(any())).thenReturn(product);
        when(productRepository.create(any())).thenReturn(product);
        when(productRepository.update(any())).thenReturn(product);

        ProductService productService = new ProductService(productRepository, mock(S3StorageService.class));
        dispatcher = new AppRequestDispatcher(List.of(new ProductController(productService, new Gson())));
    }

    @Test
    public void templateAndControllerDeclareTheSameRoutes() throws IOException {
        Set<String> templateRoutes = templateRoutes();
        assertFalse(templateRoutes.isEmpty(), "No API events found in " + TEMPLATE);
        assertEquals(templateRoutes, controllerRoutes(ProductController.class));
    }

    @ParameterizedTest(name = "{0} is registered")
    @MethodSource("templateRoutes")
    public void templateRouteIsRegistered(String route) {
        String[] parts = route.split(" ", 2);
        AwsProxyRequest request = request(parts[0], parts[1]);
        request.setPathParameters(Map.of("id", "test-id"));
        request.setBody("{\"name\":\"Test\",\"category\":\"Cat\",\"price\":10.0}");

        assertDoesNotThrow(() -> dispatcher.invoke(request), route + " should be a registered route");
    }

    @ParameterizedTest(name = "{0} {1} is NOT registered")
    @CsvSource({
        "PATCH,  /api/products",
        "PUT,    /api/products",
        "DELETE,  /api/products",
        "POST,   /api/products/{id}",
        "PATCH,  /api/products/{id}",
        "GET,    /products"
    })
    public void unregisteredRouteThrowsRouteException(String method, String path) {
        assertThrows(RouteException.class, () -> dispatcher.invoke(request(method, path)),
                method + " " + path + " should NOT be registered");
    }

    private static AwsProxyRequest request(String method, String path) {
        AwsProxyRequest request = new AwsProxyRequest();
        request.setHttpMethod(method);
        request.setResource(path);
        request.setPathParameters(new HashMap<>());
        return request;
    }

    /** Routes of every "Type: Api" event in the template. */
    static Set<String> templateRoutes() throws IOException {
        Set<String> routes = new TreeSet<>();
        // compose() returns the node tree without resolving CloudFormation tags such as !Ref
        try (Reader reader = Files.newBufferedReader(TEMPLATE)) {
            Node root = new Yaml(new LoaderOptions()).compose(reader);
            for (NodeTuple resource : entries(child(root, "Resources"))) {
                Node events = child(child(resource.getValueNode(), "Properties"), "Events");
                for (NodeTuple event : entries(events)) {
                    if ("Api".equals(text(child(event.getValueNode(), "Type")))) {
                        Node properties = child(event.getValueNode(), "Properties");
                        routes.add(text(child(properties, "Method")).toUpperCase()
                                + " " + text(child(properties, "Path")));
                    }
                }
            }
        }
        return routes;
    }

    private static Set<String> controllerRoutes(Class<?> controller) {
        Set<String> routes = new TreeSet<>();
        for (Method method : controller.getMethods()) {
            if (method.isAnnotationPresent(GetMapping.class)) {
                routes.add("GET " + BASE_PATH + method.getAnnotation(GetMapping.class).value());
            }
            if (method.isAnnotationPresent(PostMapping.class)) {
                routes.add("POST " + BASE_PATH + method.getAnnotation(PostMapping.class).value());
            }
            if (method.isAnnotationPresent(PutMapping.class)) {
                routes.add("PUT " + BASE_PATH + method.getAnnotation(PutMapping.class).value());
            }
            if (method.isAnnotationPresent(PatchMapping.class)) {
                routes.add("PATCH " + BASE_PATH + method.getAnnotation(PatchMapping.class).value());
            }
            if (method.isAnnotationPresent(DeleteMapping.class)) {
                routes.add("DELETE " + BASE_PATH + method.getAnnotation(DeleteMapping.class).value());
            }
        }
        return routes;
    }

    private static List<NodeTuple> entries(Node node) {
        return node instanceof MappingNode mapping ? mapping.getValue() : List.of();
    }

    private static Node child(Node node, String key) {
        return entries(node).stream()
                .filter(entry -> key.equals(text(entry.getKeyNode())))
                .map(NodeTuple::getValueNode)
                .findFirst().orElse(null);
    }

    private static String text(Node node) {
        return node instanceof ScalarNode scalar ? scalar.getValue() : null;
    }
}
