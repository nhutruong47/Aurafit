import { describe, it, expect, beforeEach } from 'vitest';
import {
  apiClient,
  beginLogout,
  clearAccessToken,
  endLogout,
  getAccessToken,
  setAccessToken,
} from '../apiClient';

describe('apiClient (token lifecycle & 401/network interceptors)', () => {
  beforeEach(() => {
    endLogout();
    clearAccessToken();
  });

  it('stores access token in memory only and clears it on beginLogout', () => {
    expect(getAccessToken()).toBeNull();
    setAccessToken('jwt-in-memory');
    expect(getAccessToken()).toBe('jwt-in-memory');

    beginLogout();
    expect(getAccessToken()).toBeNull();
  });

  it('attaches Authorization Bearer header only when access token exists', () => {
    const reqInterceptor = apiClient.interceptors.request.handlers[0].fulfilled;

    const withoutToken = reqInterceptor({ headers: {} });
    expect(withoutToken.headers.Authorization).toBeUndefined();

    setAccessToken('abc.123.xyz');
    const withToken = reqInterceptor({ headers: {} });
    expect(withToken.headers.Authorization).toBe('Bearer abc.123.xyz');
  });

  it('skips 401 refresh attempts for auth endpoints and during logout', async () => {
    const resRejected = apiClient.interceptors.response.handlers[0].rejected;

    const authPaths = [
      '/auth/login',
      '/auth/register/verify-otp',
      '/auth/password/reset',
      '/auth/logout',
      '/auth/refresh',
    ];

    for (const url of authPaths) {
      const err = { response: { status: 401 }, config: { url } };
      await expect(resRejected(err)).rejects.toBe(err);
    }

    beginLogout();
    const logoutErr = { response: { status: 401 }, config: { url: '/orders/my-orders' } };
    await expect(resRejected(logoutErr)).rejects.toBe(logoutErr);
  });

  it('rewrites ERR_NETWORK into a friendly 503 response', async () => {
    const resRejected = apiClient.interceptors.response.handlers[0].rejected;
    const netErr = { code: 'ERR_NETWORK', message: 'Network Error', config: { url: '/costumes' } };

    await expect(resRejected(netErr)).rejects.toMatchObject({
      response: { status: 503 },
    });
    expect(netErr.response.data.message).toContain('Máy chủ');
  });
});
