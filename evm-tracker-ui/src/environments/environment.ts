export const environment = {
  production: true,
  // Relative path: the UI is served by the same Spring Boot container as the API,
  // and `ng serve` forwards it through proxy.conf.json during development.
  apiBaseUrl: '/api/v1'
};
