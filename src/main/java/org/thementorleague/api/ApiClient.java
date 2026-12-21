package org.thementorleague.api;

import com.microsoft.playwright.APIRequestContext;
import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.options.FormData;
import com.microsoft.playwright.options.RequestOptions;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Sends HTTP requests with Playwright, without a browser. Use it to test an API directly, or to
 * create and clean up test data faster than through the UI.
 *
 * Paths are relative to baseUrl. A response with an error status does not throw: check it with
 * assertThat(response).isOK() or response.status().
 */
public class ApiClient {

    private final APIRequestContext request;
    private final Map<String, String> headers = new LinkedHashMap<>();

    public ApiClient(APIRequestContext request) {
        this.request = request;
    }

    /** Sent with every later request from this client. */
    public ApiClient withHeader(String name, String value) {
        headers.put(name, value);
        return this;
    }

    public ApiClient withBearerToken(String token) {
        return withHeader("Authorization", "Bearer " + token);
    }

    public APIResponse get(String path) {
        return request.get(path, options());
    }

    public APIResponse get(String path, Map<String, String> queryParams) {
        RequestOptions options = options();
        queryParams.forEach(options::setQueryParam);
        return request.get(path, options);
    }

    /** The body can be a JSON string, a Map or any object, which Playwright turns into JSON. */
    public APIResponse post(String path, Object jsonBody) {
        return request.post(path, json(jsonBody));
    }

    public APIResponse postForm(String path, Map<String, String> fields) {
        FormData form = FormData.create();
        fields.forEach(form::set);
        return request.post(path, options().setForm(form));
    }

    public APIResponse put(String path, Object jsonBody) {
        return request.put(path, json(jsonBody));
    }

    public APIResponse patch(String path, Object jsonBody) {
        return request.patch(path, json(jsonBody));
    }

    public APIResponse delete(String path) {
        return request.delete(path, options());
    }

    private RequestOptions json(Object body) {
        return options().setHeader("Content-Type", "application/json").setData(body);
    }

    private RequestOptions options() {
        RequestOptions options = RequestOptions.create();
        headers.forEach(options::setHeader);
        return options;
    }
}
