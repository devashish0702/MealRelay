export const ALLOWED_PUBLIC_ROLES = ['PROVIDER', 'NGO', 'VOLUNTEER'];

const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const PHONE_REGEX = /^[+0-9\-\s]{7,20}$/;
const PASSWORD_REGEX = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z\d\s])\S{8,72}$/;

export function validateLogin(values) {
  const errors = {};
  const email = (values.email || '').trim();
  const password = values.password || '';

  if (!email) {
    errors.email = 'Email is required';
  } else if (!EMAIL_REGEX.test(email)) {
    errors.email = 'Enter a valid email address';
  } else if (email.length > 150) {
    errors.email = 'Email must not exceed 150 characters';
  }

  if (!password) {
    errors.password = 'Password is required';
  }

  return errors;
}

export function validateRegistration(role, values) {
  if (!ALLOWED_PUBLIC_ROLES.includes(role)) {
    return { role: 'Public registration is restricted to PROVIDER, NGO, or VOLUNTEER' };
  }

  const errors = {};
  const fullName = (values.fullName || '').trim();
  const email = (values.email || '').trim();
  const phone = (values.phone || '').trim();
  const password = values.password || '';
  const confirmPassword = values.confirmPassword || '';
  const city = (values.city || '').trim();
  const pincode = (values.pincode || '').trim();

  if (fullName.length < 2 || fullName.length > 120) {
    errors.fullName = 'Full name must be between 2 and 120 characters';
  }
  if (!email || !EMAIL_REGEX.test(email) || email.length > 150) {
    errors.email = 'Enter a valid email address (max 150 characters)';
  }
  if (!PHONE_REGEX.test(phone)) {
    errors.phone = 'Enter a valid phone number (7-20 digits, +, -, or spaces)';
  }
  if (!PASSWORD_REGEX.test(password)) {
    errors.password = 'Use 8-72 chars with uppercase, lowercase, digit, symbol, and no spaces';
  }
  if (confirmPassword !== password) {
    errors.confirmPassword = 'Passwords do not match';
  }

  if (!city || city.length > 100) {
    errors.city = 'City is required (max 100 characters)';
  }
  if (!pincode || pincode.length > 20) {
    errors.pincode = 'Pincode is required (max 20 characters)';
  }

  if (role === 'PROVIDER' || role === 'NGO') {
    const orgName = (values.orgName || '').trim();
    const address = (values.address || '').trim();
    const permit = (values.registrationOrPermitNumber || '').trim();

    if (!orgName || orgName.length > 150) {
      errors.orgName = 'Organization name is required (max 150 characters)';
    }
    if (!address) {
      errors.address = 'Organization street address is required';
    }
    if (permit.length > 100) {
      errors.registrationOrPermitNumber = 'Permit number must not exceed 100 characters';
    }

    if (role === 'PROVIDER') {
      if (!values.providerSubtype) {
        errors.providerSubtype = 'Provider subtype is required';
      }
      if ((values.operatingHours || '').trim().length > 100) {
        errors.operatingHours = 'Operating hours must not exceed 100 characters';
      }
    } else {
      const radius = Number(values.serviceRadiusKm);
      const capacity = Number(values.beneficiaryCapacity);
      if (!Number.isInteger(radius) || radius < 1 || radius > 200) {
        errors.serviceRadiusKm = 'Service radius must be between 1 and 200 km';
      }
      if (!Number.isInteger(capacity) || capacity < 1) {
        errors.beneficiaryCapacity = 'Beneficiary capacity must be at least 1';
      }
    }
  } else if (role === 'VOLUNTEER') {
    if (!values.vehicleType) {
      errors.vehicleType = 'Vehicle type is required';
    }
    const maxCap = Number(values.maxCapacityKg);
    if (Number.isNaN(maxCap) || maxCap < 0.5 || maxCap > 1000) {
      errors.maxCapacityKg = 'Max capacity must be between 0.5 and 1000 kg';
    }
  }

  return errors;
}

export function buildRegisterPayload(role, values) {
  if (!ALLOWED_PUBLIC_ROLES.includes(role)) {
    throw new Error('Invalid registration role');
  }

  return {
    email: values.email.trim(),
    password: values.password,
    fullName: values.fullName.trim(),
    phone: values.phone.trim(),
    role,
    organization:
      role === 'PROVIDER' || role === 'NGO'
        ? {
            name: values.orgName.trim(),
            providerSubtype: role === 'PROVIDER' ? values.providerSubtype : null,
            registrationOrPermitNumber: values.registrationOrPermitNumber.trim() || null,
            address: values.address.trim(),
            city: values.city.trim(),
            pincode: values.pincode.trim(),
            operatingHours: role === 'PROVIDER' ? values.operatingHours.trim() || null : null,
            serviceRadiusKm: role === 'NGO' ? Number(values.serviceRadiusKm) : null,
            beneficiaryCapacity: role === 'NGO' ? Number(values.beneficiaryCapacity) : null,
          }
        : null,
    volunteerProfile:
      role === 'VOLUNTEER'
        ? {
            city: values.city.trim(),
            pincode: values.pincode.trim(),
            vehicleType: values.vehicleType,
            maxCapacityKg: Number(values.maxCapacityKg),
          }
        : null,
  };
}
