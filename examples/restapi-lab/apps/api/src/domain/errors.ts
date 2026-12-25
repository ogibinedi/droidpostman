export class AppError extends Error {
  constructor(
    readonly status: 400 | 401 | 404 | 500,
    readonly code: string,
    message: string,
    readonly details?: Record<string, string>,
  ) {
    super(message);
  }
}

export const notFound = (what: string) => new AppError(404, 'not_found', `${what} not found`);
export const unauthorized = () => new AppError(401, 'unauthorized', 'Missing or invalid bearer token');
export const validation = (details: Record<string, string>) =>
  new AppError(400, 'validation_error', 'Invalid request', details);
