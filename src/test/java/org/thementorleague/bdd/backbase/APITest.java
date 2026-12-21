package org.thementorleague.bdd.backbase;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.microsoft.playwright.APIRequest;
import com.microsoft.playwright.APIRequestContext;
import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.PlaywrightException;
import com.microsoft.playwright.options.RequestOptions;
import org.thementorleague.api.ApiClient;
import org.thementorleague.config.ConfigReader;

import java.util.HashMap;
import java.util.Map;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/**
 * API testing with Playwright against https://reqres.in, a free practice API.
 *
 * Every everyday API operation is here, with a comment explaining it: GET with query parameters,
 * POST, PUT, PATCH, DELETE, headers, reading the status and body, JSON parsing, mapping JSON to a
 * Java class, login tokens, negative tests, timeouts and response time.
 *
 * Run it from the IDE (the green arrow next to main), or with:
 *   ./mvnw -q test-compile exec:java -Dexec.mainClass=org.thementorleague.bdd.backbase.APITest -Dexec.classpathScope=test
 *
 * No browser is launched. reqres fakes its writes: a created user is not really saved.
 *
 * Limits: reqres allows 20 requests a minute, and only 40 a day from one IP address with the shared
 * demo key. Each run sends 17 requests, so that is two runs a day. For more, create a free account at
 * app.reqres.in and set your own key with the environment variable TEST_REQRES_APIKEY. A refused
 * request fails with "429 Too Many Requests" and reqres's own explanation.
 */
public class APITest {

    private static final String RATE_LIMITED = "reqres refused the request (429 Too Many Requests): this is its"
            + " rate limit, not a test failure.";

    private static final Gson GSON = new Gson();
    private static int passed;

    public static void main(String[] args) {
        System.out.println("API Test Start");

        // ------------------------------------------------------------------ Setup
        // Playwright.create() starts the Playwright driver. No browser is needed for API tests.
        // try-with-resources closes Playwright at the end, even when a check fails.
        try (Playwright playwright = Playwright.create()) {

            // APIRequestContext is the HTTP client: one per test, like a BrowserContext.
            //   setBaseURL           lets every request use a short path such as "/api/users"
            //   setExtraHTTPHeaders  sends these headers with every request (here, the API key)
            //   setTimeout           the longest any request may take, in milliseconds (default 30000)
            APIRequestContext request = playwright.request().newContext(new APIRequest.NewContextOptions()
                    .setBaseURL(ConfigReader.get("reqres.baseUrl"))
                    .setExtraHTTPHeaders(Map.of(
                            "x-api-key", ConfigReader.get("reqres.apiKey"),
                            "Accept", "application/json"))
                    .setTimeout(15000));

            try {
                getListOfUsers(request);
                getWithQueryParameters(request);
                getSingleUser(request);
                getUserThatDoesNotExist(request);
                failOnErrorStatus(request);
                responseTime(request);
                requestTimeout(request);
                createUserFromMap(request);
                createUserFromJavaObject(request);
                updateUserWithPut(request);
                updateUserWithPatch(request);
                deleteUser(request);
                registerSuccessfully(request);
                registerWithoutPassword(request);
                String token = loginSuccessfully(request);
                loginWithoutPassword(request);
                bearerTokenIsRefused(request, token);
            } finally {
                // Frees the responses kept in memory. Always do it when you are done with the context.
                request.dispose();
            }
        }

        System.out.println("API Test Finish: " + passed + " checks passed");
    }

    // ====================================================================== GET

    /** GET a list, read the status, headers and body, and parse the JSON. */
    private static void getListOfUsers(APIRequestContext request) {
        // GET: the path is added to the base URL, so this calls https://reqres.in/api/users
        APIResponse response = request.get("/api/users");
        expectStatus(response, 200);

        // Playwright's own assertion: passes for any status from 200 to 299
        assertThat(response).isOK();

        // The parts of a response
        int status = response.status();                   // 200
        String statusText = response.statusText();        // "OK"
        String url = response.url();                      // the full URL that was called
        String contentType = response.headers().get("content-type"); // header names are lower case
        String body = response.text();                    // the body as a String (body() gives bytes)
        System.out.println("GET " + url + " -> " + status + " " + statusText);

        check(contentType.startsWith("application/json"), "Content-Type is JSON, was " + contentType);

        // Parse the JSON body with Gson into a tree you can walk through
        JsonObject json = JsonParser.parseString(body).getAsJsonObject();
        JsonArray users = json.getAsJsonArray("data");
        check(json.get("page").getAsInt() == 1, "the first page is returned by default");
        check(users.size() == json.get("per_page").getAsInt(), "data holds per_page users");

        // Check every item in the array
        for (int i = 0; i < users.size(); i++) {
            String email = users.get(i).getAsJsonObject().get("email").getAsString();
            check(email.endsWith("@reqres.in"), "every email is on reqres.in, found " + email);
        }
    }

    /** GET with query parameters: ?page=2&per_page=3 */
    private static void getWithQueryParameters(APIRequestContext request) {
        // setQueryParam builds and encodes the query string for you: safer than writing it into the path
        APIResponse response = request.get("/api/users", RequestOptions.create()
                .setQueryParam("page", 2)
                .setQueryParam("per_page", 3));

        expectStatus(response, 200);
        JsonObject json = parse(response);
        check(json.get("page").getAsInt() == 2, "page 2 is returned");
        check(json.getAsJsonArray("data").size() == 3, "3 users per page");
        // 12 users at 3 a page makes 4 pages
        check(json.get("total_pages").getAsInt() == 4, "total_pages follows per_page");
    }

    /** GET one item and map the JSON onto a Java class. */
    private static void getSingleUser(APIRequestContext request) {
        APIResponse response = request.get("/api/users/2");
        expectStatus(response, 200);

        // Deserialisation: Gson copies JSON fields into the fields of a class with the same names
        UserResponse user = GSON.fromJson(response.text(), UserResponse.class);
        check(user.data.id == 2, "the user with id 2 is returned");
        check("Janet".equals(user.data.first_name), "user 2 is Janet, was " + user.data.first_name);
        check("janet.weaver@reqres.in".equals(user.data.email), "user 2's email");
    }

    /** Negative test: an error status does not throw, so check it yourself. */
    private static void getUserThatDoesNotExist(APIRequestContext request) {
        APIResponse response = request.get("/api/users/23");

        // By default Playwright returns 4xx and 5xx responses normally, without an exception
        expectStatus(response, 404);
        assertThat(response).not().isOK();
        check(parse(response).size() == 0, "the body of a 404 is an empty JSON object");
    }

    /** setFailOnStatusCode(true) makes an error status throw instead. */
    private static void failOnErrorStatus(APIRequestContext request) {
        try {
            request.get("/api/users/23", RequestOptions.create().setFailOnStatusCode(true));
            throw new AssertionError("A 404 should have thrown with setFailOnStatusCode(true)");
        } catch (PlaywrightException e) {
            // Useful for setup calls, where any error should stop the test straight away
            if (e.getMessage().contains("429")) {
                throw new AssertionError(RATE_LIMITED + " " + e.getMessage(), e);
            }
            check(e.getMessage().contains("404"), "the exception names the status");
        }
    }

    // ====================================================================== Timing

    /** Response time: ?delay=2 makes reqres wait 2 seconds before answering. */
    private static void responseTime(APIRequestContext request) {
        long start = System.nanoTime();
        APIResponse response = request.get("/api/users", RequestOptions.create().setQueryParam("delay", 2));
        long millis = (System.nanoTime() - start) / 1_000_000;
        System.out.println("Delayed response took " + millis + " ms");

        expectStatus(response, 200);
        check(millis >= 2000, "the response waited for the delay");
        check(millis < 10000, "the response came within 10 seconds");
    }

    /** A per-request timeout overrides the context's timeout. */
    private static void requestTimeout(APIRequestContext request) {
        try {
            request.get("/api/users", RequestOptions.create()
                    .setQueryParam("delay", 3)
                    .setTimeout(1000));       // give up after 1 second
            throw new AssertionError("The request should have timed out");
        } catch (PlaywrightException e) {
            // Playwright throws TimeoutError, a subclass of PlaywrightException
            check(e.getMessage().toLowerCase().contains("timeout"), "the request timed out after 1 s");
        }
    }

    // ====================================================================== POST, PUT, PATCH, DELETE

    /** POST with a Map as the body. Playwright turns it into JSON and sets Content-Type. */
    private static void createUserFromMap(APIRequestContext request) {
        Map<String, String> body = new HashMap<>();
        body.put("name", "morpheus");
        body.put("job", "leader");

        APIResponse response = request.post("/api/users", RequestOptions.create().setData(body));

        // 201 Created is the usual answer to a successful POST
        expectStatus(response, 201);
        JsonObject json = parse(response);
        check("morpheus".equals(json.get("name").getAsString()), "the response echoes the name");
        check(json.has("id"), "the server gives the new user an id");
        check(json.has("createdAt"), "the server adds a createdAt time");
    }

    /** POST with a Java object as the body (serialisation). */
    private static void createUserFromJavaObject(APIRequestContext request) {
        NewUser newUser = new NewUser("neo", "the one");

        // setData accepts any object and turns its fields into JSON: {"name":"neo","job":"the one"}
        APIResponse response = request.post("/api/users", RequestOptions.create().setData(newUser));

        expectStatus(response, 201);
        CreatedUser created = GSON.fromJson(response.text(), CreatedUser.class);
        check("neo".equals(created.name) && "the one".equals(created.job), "the response echoes the object");
        check(created.id != null && created.createdAt != null, "id and createdAt are set");
    }

    /** PUT replaces the whole resource. The body here is a JSON string, sent as it is. */
    private static void updateUserWithPut(APIRequestContext request) {
        APIResponse response = request.put("/api/users/2", RequestOptions.create()
                .setHeader("Content-Type", "application/json") // needed when the body is a String
                .setData("{\"name\":\"morpheus\",\"job\":\"zion resident\"}"));

        expectStatus(response, 200);
        JsonObject json = parse(response);
        check("zion resident".equals(json.get("job").getAsString()), "PUT changed the job");
        check(json.has("updatedAt"), "the server adds an updatedAt time");
    }

    /** PATCH changes only the fields you send. */
    private static void updateUserWithPatch(APIRequestContext request) {
        APIResponse response = request.patch("/api/users/2",
                RequestOptions.create().setData(Map.of("job", "captain")));

        expectStatus(response, 200);
        JsonObject json = parse(response);
        check("captain".equals(json.get("job").getAsString()), "PATCH changed the job");
        check(!json.has("name"), "PATCH sent only the job, so only the job comes back");
    }

    /** DELETE usually answers 204 No Content, with an empty body. */
    private static void deleteUser(APIRequestContext request) {
        APIResponse response = request.delete("/api/users/2");

        expectStatus(response, 204);
        check(response.body().length == 0, "a 204 response has no body");
    }

    // ====================================================================== Register and login

    private static void registerSuccessfully(APIRequestContext request) {
        // Only users that exist in reqres's list can register: eve.holt is one of them
        APIResponse response = request.post("/api/register", RequestOptions.create()
                .setData(Map.of("email", "eve.holt@reqres.in", "password", "pistol")));

        expectStatus(response, 200);
        JsonObject json = parse(response);
        check(json.get("id").getAsInt() == 4, "eve.holt is user 4");
        check(!json.get("token").getAsString().isEmpty(), "registering returns a token");
    }

    /** Negative test: read the error message from the body. */
    private static void registerWithoutPassword(APIRequestContext request) {
        APIResponse response = request.post("/api/register", RequestOptions.create()
                .setData(Map.of("email", "sydney@fife")));

        // 400 Bad Request: the request itself is wrong
        expectStatus(response, 400);
        check("Missing password".equals(parse(response).get("error").getAsString()), "the error explains why");
    }

    /** Logs in and returns the token for later requests. */
    private static String loginSuccessfully(APIRequestContext request) {
        APIResponse response = request.post("/api/login", RequestOptions.create()
                .setData(Map.of("email", "eve.holt@reqres.in", "password", "cityslicka")));

        expectStatus(response, 200);
        String token = parse(response).get("token").getAsString();
        check(!token.isEmpty(), "logging in returns a token");
        return token;
    }

    private static void loginWithoutPassword(APIRequestContext request) {
        APIResponse response = request.post("/api/login", RequestOptions.create()
                .setData(Map.of("email", "peter@klaven")));

        expectStatus(response, 400);
        check("Missing password".equals(parse(response).get("error").getAsString()), "the error explains why");
    }

    /**
     * Sends a token in the Authorization header, using this framework's ApiClient wrapper, and
     * checks an unauthorised answer.
     *
     * In a real API you would log in, then send the token with every later request. reqres's login
     * token is only a practice value: its /api endpoints accept the x-api-key header and refuse a
     * Bearer token with 401 Unauthorized. That makes it a good negative test of authorisation.
     */
    private static void bearerTokenIsRefused(APIRequestContext request, String token) {
        // withBearerToken adds "Authorization: Bearer <token>" to every request from this client
        ApiClient api = new ApiClient(request).withBearerToken(token);
        APIResponse response = api.get("/api/users/2");

        // 401 Unauthorized: the credentials are missing or not accepted
        // (403 Forbidden would mean they are accepted, but not allowed to do this)
        expectStatus(response, 401);
        check(parse(response).has("error"), "a 401 response explains the error");
    }

    // ====================================================================== Helpers

    private static JsonObject parse(APIResponse response) {
        return JsonParser.parseString(response.text()).getAsJsonObject();
    }

    /** Checks the status, and says clearly when reqres's rate limit is the reason it is wrong. */
    private static void expectStatus(APIResponse response, int expected) {
        if (response.status() == 429) {
            // reqres explains which limit was hit, and when it resets, in the body
            throw new AssertionError(RATE_LIMITED + " reqres says: " + response.text());
        }
        check(response.status() == expected, "status " + expected + " from " + response.url()
                + ", was " + response.status() + " " + response.statusText());
    }

    /** A plain check, since JUnit is not used here. Stops the run at the first failure. */
    private static void check(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError("Failed: " + description);
        }
        passed++;
        System.out.println("  PASS " + description);
    }

    // ====================================================================== JSON classes
    // Field names match the JSON names exactly, which is why some use snake_case.

    /** The body of GET /api/users/{id}. */
    static class UserResponse {
        User data;
    }

    static class User {
        int id;
        String email;
        String first_name;
        String last_name;
        String avatar;
    }

    /** The body sent to POST /api/users. */
    static class NewUser {
        String name;
        String job;

        NewUser(String name, String job) {
            this.name = name;
            this.job = job;
        }
    }

    /** The body POST /api/users sends back. */
    static class CreatedUser {
        String name;
        String job;
        String id;
        String createdAt;
    }
}
