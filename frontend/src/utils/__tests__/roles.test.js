import { describe, it, expect } from 'vitest';
import { getUserRoles, hasUserRole } from '../roles';

describe('roles RBAC helpers', () => {
  it('parses single, comma-separated, and empty roles safely', () => {
    expect(getUserRoles(null)).toEqual([]);
    expect(getUserRoles({})).toEqual([]);
    expect(getUserRoles({ role: 'CUSTOMER' })).toEqual(['CUSTOMER']);
    expect(getUserRoles({ role: 'STAFF, CUSTOMER , ' })).toEqual(['STAFF', 'CUSTOMER']);
  });

  it('enforces role hierarchy where ADMIN inherits STAFF and CUSTOMER', () => {
    const admin = { role: 'ADMIN' };
    const staff = { role: 'STAFF' };
    const customer = { role: 'CUSTOMER' };

    expect(hasUserRole(admin, 'ADMIN')).toBe(true);
    expect(hasUserRole(admin, 'STAFF')).toBe(true);
    expect(hasUserRole(admin, 'CUSTOMER')).toBe(true);

    expect(hasUserRole(staff, 'STAFF')).toBe(true);
    expect(hasUserRole(staff, 'ADMIN')).toBe(false);

    expect(hasUserRole(customer, 'CUSTOMER')).toBe(true);
    expect(hasUserRole(customer, 'STAFF')).toBe(false);
    expect(hasUserRole(customer, 'ADMIN')).toBe(false);
  });
});
