package com.trackit.login;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

import java.util.Collections;
import java.util.Enumeration;
import java.util.List;

/** The same request with X-User-Id as it was found out here, or without it when the user is unknown. */
class RequestOfUser extends HttpServletRequestWrapper {

    private final String user;

    RequestOfUser(HttpServletRequest request, String user) {
        super(request);
        this.user = user;
    }

    @Override
    public String getHeader(String name) {
        return isUser(name) ? user : super.getHeader(name);
    }

    @Override
    public Enumeration<String> getHeaders(String name) {
        if (!isUser(name)) return super.getHeaders(name);
        return user == null ? Collections.emptyEnumeration() : Collections.enumeration(List.of(user));
    }

    @Override
    public Enumeration<String> getHeaderNames() {
        List<String> names = Collections.list(super.getHeaderNames());
        names.removeIf(RequestOfUser::isUser);
        if (user != null) names.add(LoginFilter.USER_HEADER);
        return Collections.enumeration(names);
    }

    private static boolean isUser(String name) {
        return LoginFilter.USER_HEADER.equalsIgnoreCase(name);
    }
}
