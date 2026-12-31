package com.example.PaymentService.GlobalException;

import com.razorpay.RazorpayException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.MethodArgumentNotValidException;
import jakarta.validation.ConstraintViolationException;

import java.time.LocalDateTime;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest req){
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getDefaultMessage())
                .findFirst()
                .orElse("Request validation failed");
        ApiError error = new ApiError(LocalDateTime.now(), HttpStatus.BAD_REQUEST,
                "Invalid Inputs", message, req.getRequestURI());
        return ResponseEntity.badRequest().body(error);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiError> handleConstraintViolation(ConstraintViolationException ex, HttpServletRequest req){
        String message = ex.getConstraintViolations().stream()
                .map(violation -> violation.getMessage())
                .findFirst()
                .orElse("Request validation failed");
        ApiError error = new ApiError(LocalDateTime.now(), HttpStatus.BAD_REQUEST,
                "Invalid Inputs", message, req.getRequestURI());
        return ResponseEntity.badRequest().body(error);
    }

    @ExceptionHandler(BadRequestExceptionClass.class)
    public ResponseEntity<ApiError> handle(BadRequestExceptionClass ex, HttpServletRequest req){
        ApiError e=new ApiError(LocalDateTime.now(), HttpStatus.BAD_REQUEST, ex.getMessage(), "Invalid Inputs",req.getRequestURI());
        return new ResponseEntity<>(e,HttpStatus.BAD_REQUEST);
    }
    @ExceptionHandler(RazorpayException.class)
    public ResponseEntity<ApiError> handleRazorpay(RazorpayException ex, HttpServletRequest req){
        ApiError e=new ApiError(LocalDateTime.now(), HttpStatus.INTERNAL_SERVER_ERROR, ex.getMessage(), "Payment Gateway Error",req.getRequestURI());
        return new ResponseEntity<>(e,HttpStatus.INTERNAL_SERVER_ERROR);
    }
    @ExceptionHandler(RazorpayExceptionClass.class)
    public ResponseEntity<ApiError> handleRazorpay(RazorpayExceptionClass ex, HttpServletRequest req){
        ApiError e=new ApiError(LocalDateTime.now(), HttpStatus.INTERNAL_SERVER_ERROR, ex.getMessage(), "Payment Gateway Error",req.getRequestURI());
        return new ResponseEntity<>(e,HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
