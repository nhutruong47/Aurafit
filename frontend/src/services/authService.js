import { requestApi } from './http/request';

const requestAuthApi = async (config, fallbackMessage) => {
  return requestApi(config, fallbackMessage);
};

export const requestRegistrationOtp = async ({ email, fullName, phone, password }) =>
  requestAuthApi(
    {
      url: '/auth/register/request-otp',
      method: 'POST',
      data: { email, fullName, phone, password },
    },
    'Không thể đăng ký và gửi mã OTP.'
  );

export const verifyOtpAndRegister = async ({ email, otpCode }) =>
  requestAuthApi(
    {
      url: '/auth/register/verify-otp',
      method: 'POST',
      data: { email, otpCode },
    },
    'Không thể hoàn tất đăng ký.'
  );

export const loginUser = async (credentials) =>
  requestAuthApi(
    {
      url: '/auth/login',
      method: 'POST',
      data: credentials,
    },
    'Không thể đăng nhập.'
  );

export const logoutUser = async () =>
  requestAuthApi(
    {
      url: '/auth/logout',
      method: 'POST',
    },
    'Không thể đăng xuất.'
  );

export const requestPasswordResetOtp = async ({ email }) =>
  requestAuthApi(
    {
      url: '/auth/password/request-otp',
      method: 'POST',
      data: { email },
    },
    'Không thể gửi mã đặt lại mật khẩu.'
  );

export const resetPassword = async ({ email, otpCode, newPassword }) =>
  requestAuthApi(
    {
      url: '/auth/password/reset',
      method: 'POST',
      data: { email, otpCode, newPassword },
    },
    'Không thể đặt lại mật khẩu.'
  );
