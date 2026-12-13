package br.com.treinamento.architecture.infrastructure.adapters.in.web.exception;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import org.slf4j.Logger;
import static org.slf4j.LoggerFactory.getLogger;

import tools.jackson.databind.exc.InvalidFormatException;

import br.com.treinamento.architecture.core.application.order.exception.OrderNotFoundException;
import br.com.treinamento.architecture.core.domain.exception.DomainException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;

@RestControllerAdvice
public class OrderManagementHandler extends ResponseEntityExceptionHandler {
	private static final Logger logger = getLogger(OrderManagementHandler.class);

	private final HandleValidationRetrieveFields retrieveFields;

	private final HandleInvalidFormatRetrieveFields invalidFormatRetrieveFields;

	public OrderManagementHandler(HandleValidationRetrieveFields retrieveFields,
			HandleInvalidFormatRetrieveFields invalidFormatRetrieveFields) {
		this.retrieveFields = retrieveFields;
		this.invalidFormatRetrieveFields = invalidFormatRetrieveFields;
	}

	@ExceptionHandler(DomainException.class)
	public ResponseEntity<ProblemDetail> handleDomainException(
			DomainException exception, HttpServletRequest request) {

		logger.error("DomainException: {}",
				exception.getMessage(), exception);

		return buildProblemDetail(
				HttpStatus.BAD_REQUEST,
				"Domain validation failed",
				exception.getErrorCode(),
				exception.getErrorDescription(),
				exception.getFields(),
				request);
	}

	/**
	 * Handler para erros de deserialização do jackson. Trata enums com valores
	 * errados.
	 *
	 * @param exception a exceção
	 * @return response
	 */
	@ExceptionHandler(InvalidFormatException.class)
	public ResponseEntity<ProblemDetail> handleInvalidFormatException(
			InvalidFormatException exception, HttpServletRequest request) {
		var fields = new HashMap<String, String>();

		String fieldsMessage = invalidFormatRetrieveFields.returnFieldsHandleInvalid(exception, fields);

		messageLog(exception);

		return buildProblemDetail(
				HttpStatus.BAD_REQUEST,
				"Invalid request",
				"invalid_request",
				String.format("Invalid fields: %s", fieldsMessage),
				fields,
				request);
	}

	@ExceptionHandler({ BindException.class, WebExchangeBindException.class, ConstraintViolationException.class })
	public ResponseEntity<ProblemDetail> handleValidationException(
			Throwable exception, HttpServletRequest request) {
		return buildValidationProblem(
				exception, HttpStatus.BAD_REQUEST, request.getRequestURI(), HttpHeaders.EMPTY);
	}

	@ExceptionHandler(OrderNotFoundException.class)
	public ResponseEntity<ProblemDetail> handleOrderNotFoundException(
			OrderNotFoundException exception, HttpServletRequest request) {

		return buildProblemDetail(
				HttpStatus.NOT_FOUND,
				"Order not found",
				exception.getErrorCode(),
				exception.getErrorDescription(),
				exception.getFields(),
				request);
	}

	@ExceptionHandler(RuntimeException.class)
	public ResponseEntity<ProblemDetail> handleRuntimeException(
			RuntimeException exception, HttpServletRequest request) {

		logger.error("An unexpected error occurred", exception);

		return buildProblemDetail(
				HttpStatus.INTERNAL_SERVER_ERROR,
				"Internal server error",
				"internal_server_error",
				"An unexpected error occurred",
				null,
				request);
	}

	private <T> void messageLog(T exception) {
		if (logger.isWarnEnabled()) {
			logger.warn("Ocorreu a seguinte exceção: {}", exception.toString());
		}
	}

	public ResponseEntity<ProblemDetail> handleInvalidPayload(
			HttpMessageNotReadableException exception, HttpServletRequest request) {
		return buildInvalidPayloadProblem(
				exception, HttpStatus.BAD_REQUEST, request.getRequestURI(), HttpHeaders.EMPTY);
	}

	@Override
	protected ResponseEntity<Object> handleHttpMessageNotReadable(
			HttpMessageNotReadableException exception,
			HttpHeaders headers,
			HttpStatusCode status,
			WebRequest request) {

		return asObjectResponse(buildInvalidPayloadProblem(
				exception, status, getRequestUri(request), headers));
	}

	private ResponseEntity<ProblemDetail> buildInvalidPayloadProblem(
			HttpMessageNotReadableException exception,
			HttpStatusCode status,
			String requestUri,
			HttpHeaders headers) {
		var fields = new HashMap<String, String>();

		if (exception.getCause() instanceof InvalidFormatException invalidFormat) {
			String fieldsMessage = invalidFormatRetrieveFields.returnFieldsHandleInvalid(
					invalidFormat, fields);

			String detail = fields.isEmpty()
					? "The request body is invalid or malformed."
					: "Invalid payload: " + fieldsMessage;

			return buildProblemDetail(
					status,
					"Invalid payload",
					"invalid_payload",
					detail,
					fields,
					requestUri,
					headers);
		}

		return buildProblemDetail(
				status,
				"Invalid payload",
				"invalid_payload",
				"The request body is invalid or malformed.",
				fields,
				requestUri,
				headers);
	}

	public ResponseEntity<ProblemDetail> handleMethodArgumentTypeMismatch(
			MethodArgumentTypeMismatchException exception, HttpServletRequest request) {
		return buildMethodArgumentTypeMismatchProblem(
				exception, HttpStatus.BAD_REQUEST, request.getRequestURI(), HttpHeaders.EMPTY);
	}

	@Override
	protected ResponseEntity<Object> handleTypeMismatch(
			TypeMismatchException exception,
			HttpHeaders headers,
			HttpStatusCode status,
			WebRequest request) {

		if (exception instanceof MethodArgumentTypeMismatchException mismatchException) {
			return asObjectResponse(buildMethodArgumentTypeMismatchProblem(
					mismatchException, status, getRequestUri(request), headers));
		}

		return super.handleTypeMismatch(exception, headers, status, request);
	}

	private ResponseEntity<ProblemDetail> buildMethodArgumentTypeMismatchProblem(
			MethodArgumentTypeMismatchException exception,
			HttpStatusCode status,
			String requestUri,
			HttpHeaders headers) {
		String fieldName = exception.getName();

		String validationMessage =
				invalidFormatRetrieveFields.buildValidationMessage(
						exception.getRequiredType()
				);

		var fields = new HashMap<String, String>();

		fields.put(fieldName, validationMessage);

		return buildProblemDetail(
				status,
				"Invalid request",
				"invalid_request",
				"Invalid fields: " + fieldName,
				fields,
				requestUri,
				headers
		);
	}

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(
			MethodArgumentNotValidException exception,
			HttpHeaders headers,
			HttpStatusCode status,
			WebRequest request) {

		return asObjectResponse(buildValidationProblem(
				exception, status, getRequestUri(request), headers));
	}

	private ResponseEntity<ProblemDetail> buildValidationProblem(
			Throwable exception,
			HttpStatusCode status,
			String requestUri,
			HttpHeaders headers) {
		var fields = new HashMap<String, String>();

		String fieldsMessage = retrieveFields.returnFieldsHandleValidation(exception, fields);

		messageLog(exception);

		return buildProblemDetail(
				status,
				"Invalid request",
				"invalid_request",
				String.format("Invalid fields: %s", fieldsMessage),
				fields,
				requestUri,
				headers);
	}

	@Override
	protected ResponseEntity<Object> handleNoResourceFoundException(
			NoResourceFoundException exception,
			HttpHeaders headers,
			HttpStatusCode status,
			WebRequest request) {

		return asObjectResponse(buildProblemDetail(
				status,
				"Resource not found",
				"resource_not_found",
				"The requested resource was not found.",
				Map.of(),
				getRequestUri(request),
				headers));
	}

	@Override
	protected ResponseEntity<Object> handleHttpRequestMethodNotSupported(
			HttpRequestMethodNotSupportedException exception,
			HttpHeaders headers,
			HttpStatusCode status,
			WebRequest request) {

		return asObjectResponse(buildProblemDetail(
				status,
				"Method not allowed",
				"method_not_allowed",
				"The HTTP method is not supported for this resource.",
				Map.of(),
				getRequestUri(request),
				headers));
	}

	@Override
	protected ResponseEntity<Object> handleHttpMediaTypeNotAcceptable(
			HttpMediaTypeNotAcceptableException exception,
			HttpHeaders headers,
			HttpStatusCode status,
			WebRequest request) {

		return asObjectResponse(buildProblemDetail(
				status,
				"Not acceptable",
				"not_acceptable",
				"The requested response media type is not supported.",
				Map.of(),
				getRequestUri(request),
				headers));
	}

	@Override
	protected ResponseEntity<Object> handleHttpMediaTypeNotSupported(
			HttpMediaTypeNotSupportedException exception,
			HttpHeaders headers,
			HttpStatusCode status,
			WebRequest request) {

		return asObjectResponse(buildProblemDetail(
				status,
				"Unsupported media type",
				"unsupported_media_type",
				"The request content type is not supported.",
				Map.of(),
				getRequestUri(request),
				headers));
	}

	private ResponseEntity<ProblemDetail> buildProblemDetail(
			HttpStatusCode status,
			String title,
			String errorCode,
			String detail,
			Map<String, String> fields,
			HttpServletRequest request) {

		return buildProblemDetail(
				status,
				title,
				errorCode,
				detail,
				fields,
				request.getRequestURI(),
				HttpHeaders.EMPTY);
	}

	private ResponseEntity<ProblemDetail> buildProblemDetail(
			HttpStatusCode status,
			String title,
			String errorCode,
			String detail,
			Map<String, String> fields,
			String requestUri,
			HttpHeaders headers) {

		ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(status, detail);
		problemDetail.setType(URI.create("urn:architecture:problem:" + errorCode));
		problemDetail.setTitle(title);
		problemDetail.setInstance(URI.create(requestUri));
		problemDetail.setProperty("errorCode", errorCode);
		problemDetail.setProperty("fields", fields == null ? Map.of() : fields);

		HttpHeaders responseHeaders = new HttpHeaders();
		responseHeaders.putAll(headers);
		responseHeaders.setContentType(MediaType.APPLICATION_PROBLEM_JSON);

		return ResponseEntity.status(status).headers(responseHeaders).body(problemDetail);
	}

	private ResponseEntity<Object> asObjectResponse(ResponseEntity<ProblemDetail> response) {
		return new ResponseEntity<>(
				response.getBody(), response.getHeaders(), response.getStatusCode());
	}

	private String getRequestUri(WebRequest request) {
		return ((ServletWebRequest) request).getRequest().getRequestURI();
	}

}
