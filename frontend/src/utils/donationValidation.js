import { fromDatetimeLocalValue } from './formatters';

export const FOOD_CATEGORIES = [
  'COOKED_MEAL',
  'PACKAGED_FOOD',
  'BAKERY',
  'FRUITS',
  'VEGETABLES',
  'OTHER',
];

export const DIETARY_TYPES = ['VEG', 'NON_VEG', 'VEGAN', 'MIXED'];
export const QUANTITY_UNITS = ['SERVINGS', 'KG', 'BOXES', 'PACKETS'];
export const APPROVAL_POLICIES = ['AUTO_APPROVE', 'PROVIDER_APPROVAL_REQUIRED'];

export function validateDonationForm(values) {
  const errors = {};
  const foodName = (values.foodName || '').trim();
  const totalQty = Number(values.totalQuantity);
  const pickupAddress = (values.pickupAddress || '').trim();
  const city = (values.city || '').trim();
  const state = (values.state || '').trim();
  const imageUrl = (values.imageUrl || '').trim();

  if (!foodName || foodName.length > 150) {
    errors.foodName = 'Food name is required (max 150 characters)';
  }
  if (!values.foodCategory) {
    errors.foodCategory = 'Food category is required';
  }
  if (!Number.isInteger(totalQty) || totalQty < 1 || totalQty > 100000) {
    errors.totalQuantity = 'Total quantity must be a whole number between 1 and 100,000';
  }
  if (!values.quantityUnit) {
    errors.quantityUnit = 'Quantity unit is required';
  }
  if (!pickupAddress) {
    errors.pickupAddress = 'Pickup address is required';
  }
  if (!city || city.length > 100) {
    errors.city = 'City is required (max 100 characters)';
  }
  if (!state || state.length > 100) {
    errors.state = 'State is required (max 100 characters)';
  }
  if (imageUrl && !/^https?:\/\/.+/.test(imageUrl)) {
    errors.imageUrl = 'Image URL must start with http:// or https://';
  }
  if ((values.storageInstructions || '').length > 255) {
    errors.storageInstructions = 'Storage instructions must not exceed 255 characters';
  }
  if (!values.foodSafetyAccepted) {
    errors.foodSafetyAccepted = 'You must confirm food safety compliance';
  }

  const now = new Date();
  const expiryIso = fromDatetimeLocalValue(values.expiryAt);
  const pickupIso = fromDatetimeLocalValue(values.pickupDeadline);
  const preparedIso = fromDatetimeLocalValue(values.preparedAt);

  if (!expiryIso || new Date(expiryIso) <= now) {
    errors.expiryAt = 'Expiry timestamp must be in the future';
  }
  if (!pickupIso || new Date(pickupIso) <= now) {
    errors.pickupDeadline = 'Pickup deadline must be in the future';
  }
  if (expiryIso && pickupIso && new Date(pickupIso) > new Date(expiryIso)) {
    errors.pickupDeadline = 'Pickup deadline cannot be later than expiry time';
  }

  if (values.foodCategory === 'COOKED_MEAL' && !preparedIso) {
    errors.preparedAt = 'Prepared time is required for cooked meals';
  } else if (preparedIso) {
    const prepDate = new Date(preparedIso);
    if (prepDate > now) {
      errors.preparedAt = 'Prepared time cannot be in the future';
    } else if (
      values.foodCategory === 'COOKED_MEAL' &&
      now.getTime() - prepDate.getTime() > 12 * 60 * 60 * 1000
    ) {
      errors.preparedAt = 'Cooked meals prepared more than 12 hours ago cannot be listed';
    } else if (expiryIso && prepDate >= new Date(expiryIso)) {
      errors.preparedAt = 'Prepared time must be earlier than expiry time';
    }
  }

  return errors;
}

export function buildDonationPayload(values, { includeOrgId = true } = {}) {
  const base = {
    foodName: values.foodName.trim(),
    description: values.description?.trim() || null,
    foodCategory: values.foodCategory,
    dietaryType: values.dietaryType || 'MIXED',
    totalQuantity: Number(values.totalQuantity),
    quantityUnit: values.quantityUnit,
    preparedAt: fromDatetimeLocalValue(values.preparedAt),
    expiryAt: fromDatetimeLocalValue(values.expiryAt),
    pickupDeadline: fromDatetimeLocalValue(values.pickupDeadline),
    pickupAddress: values.pickupAddress.trim(),
    city: values.city.trim(),
    state: values.state.trim(),
    imageUrl: values.imageUrl?.trim() || null,
    latitude: null,
    longitude: null,
    storageInstructions: values.storageInstructions?.trim() || null,
    foodSafetyAccepted: Boolean(values.foodSafetyAccepted),
    approvalPolicy: values.approvalPolicy || 'AUTO_APPROVE',
  };

  if (includeOrgId) {
    base.organizationId = values.organizationId || null;
  }
  return base;
}
