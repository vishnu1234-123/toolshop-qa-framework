package com.vishnu.toolshop.tests.api;
import com.vishnu.toolshop.api.ApiSpec;
import com.vishnu.toolshop.api.AuthApi;
import com.vishnu.toolshop.api.UsersApi;
import io.restassured.response.Response;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import static io.restassured.RestAssured.given;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;

public class SecurityApiTest {

    private static final String CUSTOMER1_EMAIL="customer@practicesoftwaretesting.com";
    private static final String CUSTOMER2_EMAIL="customer2@practicesoftwaretesting.com";
    private static final String PASSWORD="welcome01";

    private String customer1Token;
    private String customer2Token;
    private String customer1Id;
    private String customer1InvoiceId;

    @BeforeClass
    public void setUp(){
        customer1Token=AuthApi.token(CUSTOMER1_EMAIL,PASSWORD);
        customer2Token=AuthApi.token(CUSTOMER2_EMAIL,PASSWORD);

        Object id=UsersApi.me(customer1Token).then().statusCode(200).extract().path("id");
        customer1Id=String.valueOf(id);

        Object invoiceId=given().spec(ApiSpec.base()).auth().oauth2(customer1Token)
                .when().get("/invoices")
                .then().statusCode(200).extract().path("data[0].id");
        assertNotNull(invoiceId,"customer 1 needs at least one seeded invoice");
        customer1InvoiceId=String.valueOf(invoiceId);
    }

    @Test(description = "Profile without a token is rejected with 401")
    public void profileWithTokenIsUnauthorized(){
        UsersApi.meWithoutToken().then().statusCode(401);
    }

    @Test(description = "User list without token is rejected with 401")
    public void userListWithoutTokenIsUnauthorized(){
        given().spec(ApiSpec.base()).when().get("/users").then().statusCode(401);
    }

    @Test(description = "A customer cannot list all users (admin only): 403")
    public void customerCannotListUsers(){
        UsersApi.list(customer1Token).then().statusCode(403);
    }

    @Test(description = "Control: a customer can read their own profile")
    public void customerCanReadOwnProfile(){
        UsersApi.me(customer1Token).then().statusCode(200);
        given().spec(ApiSpec.base()).auth().oauth2(customer1Token).when().get("/users/"+customer1Id).then().statusCode(200);
    }

    @Test(description = "Control: a customer can read their own invoice")
    public void customerCanReadOwnInvoice(){
        given().spec(ApiSpec.base()).auth().oauth2(customer1Token).when().get("/invoices/"+customer1InvoiceId).then().statusCode(200);
    }

    @Test(description = "Customer 2 cannot read customer 1's profile (API answers 404)")
    public void customerCannotReadAnotherCustomersProfile(){
        Response response=given().spec(ApiSpec.base()).auth().oauth2(customer2Token).when().get("/users/"+customer1Id);
        assertEquals(response.statusCode(),404,"another user's profile must not be readable");
        assertFalse(response.asString().contains(CUSTOMER1_EMAIL),"response body must not leak the other user's data");
    }

    @Test(description = "Customer 2 cannot read customer 1's invoice (API answers 404)")
    public void customerCannotReadAnotherCustomersInvoice(){
        Response response=given().spec(ApiSpec.base()).auth().oauth2(customer2Token).when().get("/invoices/"+customer1InvoiceId);
        assertEquals(response.statusCode(),404,"another user's invoice must not be readable");
        assertFalse(response.asString().contains(CUSTOMER1_EMAIL),"response body must not leak the other user's data");
    }
}
