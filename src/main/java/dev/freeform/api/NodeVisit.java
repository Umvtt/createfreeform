package dev.freeform.api;

/**
 * @param route    the route the build is on
 * @param node     index of the node, 0 is the drive
 * @param stopping false when the build only passes through
 */
public record NodeVisit(RouteHandle route, int node, boolean stopping) {}
