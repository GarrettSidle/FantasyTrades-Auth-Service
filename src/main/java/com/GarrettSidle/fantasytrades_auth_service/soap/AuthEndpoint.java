package com.garrettsidle.fantasytrades_auth_service.soap;

import com.garrettsidle.fantasytrades_auth_service.model.User;
import com.garrettsidle.fantasytrades_auth_service.service.AuthService;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;

import java.util.Optional;
import javax.xml.datatype.XMLGregorianCalendar;
import javax.xml.datatype.DatatypeFactory;
import javax.xml.datatype.DatatypeConfigurationException;
import java.util.GregorianCalendar;
import java.time.ZonedDateTime;

import com.garrettsidle.fantasytrades_auth_service.soap.schema.AuthenticateRequest;
import com.garrettsidle.fantasytrades_auth_service.soap.schema.AuthenticateResponse;
import com.garrettsidle.fantasytrades_auth_service.soap.schema.LogoutRequest;
import com.garrettsidle.fantasytrades_auth_service.soap.schema.LogoutResponse;
import com.garrettsidle.fantasytrades_auth_service.soap.schema.ValidateSessionRequest;
import com.garrettsidle.fantasytrades_auth_service.soap.schema.ValidateSessionResponse;
import com.garrettsidle.fantasytrades_auth_service.soap.schema.GetUserProfileRequest;
import com.garrettsidle.fantasytrades_auth_service.soap.schema.GetUserProfileResponse;
import com.garrettsidle.fantasytrades_auth_service.soap.schema.RegisterRequest;
import com.garrettsidle.fantasytrades_auth_service.soap.schema.RegisterResponse;

// namespace from XSD
@Endpoint
public class AuthEndpoint {
  private static final String NAMESPACE_URI = "http://example.com/auth";
  private final AuthService authService;

  public AuthEndpoint(AuthService authService) {
    this.authService = authService;
  }

  @PayloadRoot(namespace = NAMESPACE_URI, localPart = "AuthenticateRequest")
  @ResponsePayload
  public AuthenticateResponse authenticate(@RequestPayload AuthenticateRequest request) {
    AuthenticateResponse resp = new AuthenticateResponse();

    String username = request.getUsername();
    String passwordHashOrPlain = request.getPasswordHash();
    boolean clientHashed = request.isClientHashed() != null && request.isClientHashed();

    var sessionOpt = authService.authenticate(username, passwordHashOrPlain, clientHashed);
    if (sessionOpt.isPresent()) {
      resp.setSuccess(true);
      resp.setSessionId(sessionOpt.get());
      resp.setMessage("OK");
    } else {
      resp.setSuccess(false);
      resp.setMessage("Authentication failed");
    }
    return resp;
  }

  @PayloadRoot(namespace = NAMESPACE_URI, localPart = "RegisterRequest")
  @ResponsePayload
  public RegisterResponse register(@RequestPayload RegisterRequest request) {
    RegisterResponse response = new RegisterResponse();
    
    try {
          authService.register(request.getUsername(), request.getPassword(), 
              request.getFirstName(), request.getLastName());
        response.setSuccess(true);
        response.setMessage("Registration successful");
    } catch (IllegalArgumentException e) {
        response.setSuccess(false);
        response.setMessage(e.getMessage());
    }
    
    return response;
  }

  @PayloadRoot(namespace = NAMESPACE_URI, localPart = "LogoutRequest")
  @ResponsePayload
  public LogoutResponse logout(@RequestPayload LogoutRequest request) {
    LogoutResponse response = new LogoutResponse();
    boolean success = authService.logout(request.getSessionId());
    response.setSuccess(success);
    response.setMessage(success ? "Successfully logged out" : "Logout failed");
    return response;
  }

  @PayloadRoot(namespace = NAMESPACE_URI, localPart = "ValidateSessionRequest")
  @ResponsePayload
  public ValidateSessionResponse validateSession(@RequestPayload ValidateSessionRequest request) {
    ValidateSessionResponse response = new ValidateSessionResponse();
    boolean valid = authService.validateSession(request.getSessionId());
    response.setValid(valid);
    response.setMessage(valid ? "Session is valid" : "Session is invalid or expired");
    return response;
  }

  @PayloadRoot(namespace = NAMESPACE_URI, localPart = "GetUserProfileRequest")
  @ResponsePayload
  public GetUserProfileResponse getUserProfile(@RequestPayload GetUserProfileRequest request) {
    GetUserProfileResponse response = new GetUserProfileResponse();
    Optional<User> userOpt;
    
    if (request.getSessionId() != null && !request.getSessionId().isEmpty()) {
      userOpt = authService.getUserProfileBySession(request.getSessionId());
    } else if (request.getUserId() != null && !request.getUserId().isEmpty()) {
      userOpt = authService.getUserProfileById(request.getUserId());
    } else {
      response.setSuccess(false);
      response.setMessage("Either sessionId or userId must be provided");
      return response;
    }

    if (userOpt.isPresent()) {
      User user = userOpt.get();
      response.setSuccess(true);
      response.setUsername(user.getUsername());
      response.setUserId(user.getId().toString());
      response.setFirstName(user.getFirstName());
      response.setLastName(user.getLastName());
    } else {
      response.setSuccess(false);
      response.setMessage("User not found");
    }
    
    return response;
  }

  private XMLGregorianCalendar toXmlGregorian(ZonedDateTime zdt) {
    if (zdt == null) return null;
    try {
      GregorianCalendar cal = GregorianCalendar.from(zdt);
      return DatatypeFactory.newInstance().newXMLGregorianCalendar(cal);
    } catch (DatatypeConfigurationException e) {
      // If conversion fails, return null so the element will be absent
      return null;
    }
  }
}
