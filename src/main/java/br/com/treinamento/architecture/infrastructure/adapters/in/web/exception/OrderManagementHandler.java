package br.com.treinamento.architecture.infrastructure.adapters.in.web.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;

import tools.jackson.databind.exc.InvalidFormatException;

import br.com.treinamento.architecture.core.application.order.exception.OrderNotFoundException;
import br.com.treinamento.architecture.core.domain.exception.DomainException;
import jakarta.validation.ConstraintViolationException;

import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import org.slf4j.Logger;
import static org.slf4j.LoggerFactory.getLogger;

import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
public class OrderManagementHandler {
	private static final Logger logger = getLogger(OrderManagementHandler.class);

	private final HandleValidationRetrieveFields retrieveFields;

	private final HandleInvalidFormatRetrieveFields invalidFormatRetrieveFields;

	public OrderManagementHandler(HandleValidationRetrieveFields retrieveFields,
			HandleInvalidFormatRetrieveFields invalidFormatRetrieveFields) {
		this.retrieveFields = retrieveFields;
		this.invalidFormatRetrieveFields = invalidFormatRetrieveFields;
	}

	@ExceptionHandler(DomainException.class)
	public ResponseEntity<ErrorResponse> handleDomainException(
			DomainException exception) {

		logger.error("DomainException: {}",
				exception.getMessage(), exception);

		return buildErrorResponse(
				HttpStatus.BAD_REQUEST,
				exception.getErrorCode(),
				exception.getErrorDescription(),
				exception.getFields());
	}

	/**
	 * Handler para erros de deserialização do jackson. Trata enums com valores
	 * errados.
	 *
	 * @param exception a exceção
	 * @return response
	 */
	@ExceptionHandler(InvalidFormatException.class)
	public ResponseEntity<ErrorResponse> handleInvalidFormatException(InvalidFormatException exception) {
		var fields = new HashMap<String, String>();

		String fieldsMessage = invalidFormatRetrieveFields.returnFieldsHandleInvalid(exception, fields);

		messageLog(exception);

		return ResponseEntity.badRequest()
				.contentType(MediaType.APPLICATION_JSON)
				.body(ErrorResponse.builder()
						.httpStatusCode(HttpStatus.BAD_REQUEST.value())
						.errorCode("invalid_request")
						.message(String.format("Campos inválidos: %s", fieldsMessage))
						.fields(fields)
						.build());
	}

	@ExceptionHandler({ BindException.class, WebExchangeBindException.class, ConstraintViolationException.class })
	public ResponseEntity<ErrorResponse> handleValidationException(Throwable exception) {
		var fields = new HashMap<String, String>();

		String fieldsMessage = retrieveFields.returnFieldsHandleValidation(exception, fields);

		messageLog(exception);

		return ResponseEntity.badRequest()
				.contentType(MediaType.APPLICATION_JSON)
				.body(ErrorResponse.builder()
						.httpStatusCode(HttpStatus.BAD_REQUEST.value())
						.errorCode("invalid_request")
						.message(String.format("Campos inválidos: %s", fieldsMessage))
						.fields(fields)
						.build());
	}

	@ExceptionHandler(OrderNotFoundException.class)
	public ResponseEntity<ErrorResponse> handleOrderNotFoundException(
			OrderNotFoundException exception) {

		return buildErrorResponse(
				HttpStatus.NOT_FOUND,
				exception.getErrorCode(),
				exception.getErrorDescription(),
				exception.getFields());
	}

	@ExceptionHandler(RuntimeException.class)
	public ResponseEntity<ErrorResponse> handleRuntimeException(
			RuntimeException exception) {

		logger.error("An unexpected error occurred", exception);

		return buildErrorResponse(
				HttpStatus.INTERNAL_SERVER_ERROR,
				"internal_server_error",
				"An unexpected error occurred",
				null);
	}

	private <T> void messageLog(T exception) {
		if (logger.isWarnEnabled()) {
			logger.warn("Ocorreu a seguinte exceção: {}", exception.toString());
		}
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<ErrorResponse> handleInvalidPayload(HttpMessageNotReadableException exception) {

		var fields = new HashMap<String, String>();

		if (exception.getCause() instanceof InvalidFormatException invalidFormat) {
			String fieldsMessage = invalidFormatRetrieveFields.returnFieldsHandleInvalid(
					invalidFormat, fields);

			return ResponseEntity.status(HttpStatus.BAD_REQUEST)
					.contentType(MediaType.APPLICATION_JSON)
					.body(ErrorResponse.builder()
							.httpStatusCode(HttpStatus.BAD_REQUEST.value())
							.errorCode("invalid_payload")
							.message("Payload inválido: " + fieldsMessage)
							.fields(fields)
							.build());
		}

		return ResponseEntity.status(HttpStatus.BAD_REQUEST)
				.contentType(MediaType.APPLICATION_JSON)
				.body(ErrorResponse.builder()
						.httpStatusCode(HttpStatus.BAD_REQUEST.value())
						.errorCode("invalid_payload")
						.message("O corpo da requisição é inválido ou está malformado")
						.fields(fields)
						.build());
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	public ResponseEntity<ErrorResponse> handleMethodArgumentTypeMismatch(
			MethodArgumentTypeMismatchException exception) {

		String fieldName = exception.getName();

		String validationMessage =
				invalidFormatRetrieveFields.buildValidationMessage(
						exception.getRequiredType()
				);

		var fields = new HashMap<String, String>();

		fields.put(fieldName, validationMessage);

		return buildErrorResponse(
				HttpStatus.BAD_REQUEST,
				"invalid_request",
				"Campos inválidos: " + fieldName,
				fields
		);
	}

	private ResponseEntity<ErrorResponse> buildErrorResponse(
			HttpStatus status,
			String errorCode,
			String message,
			Map<String, String> fields) {

		return ResponseEntity.status(status)
				.contentType(MediaType.APPLICATION_JSON)
				.body(ErrorResponse.builder()
						.httpStatusCode(status.value())
						.errorCode(errorCode)
						.message(message)
						.fields(fields)
						.build());
	}

}
