package com.shop404.catalog.controller;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Fallback per percorsi /api non riconosciuti: mantiene il contratto XML anche
 * sugli endpoint inesistenti, evitando la pagina HTML di errore del container.
 */
@WebServlet("/api/*")
public class ApiNotFoundServlet extends HttpServlet {
    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        send(response);
    }
    @Override protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        send(response);
    }
    @Override protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        send(response);
    }
    @Override protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        send(response);
    }
    @Override protected void doPatch(HttpServletRequest request, HttpServletResponse response) throws IOException {
        send(response);
    }
    @Override protected void doHead(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        response.setContentType("application/xml; charset=UTF-8");
    }
    private static void send(HttpServletResponse response) throws IOException {
        CategoriesXmlServlet.sendXmlError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint API non trovato");
    }
}
