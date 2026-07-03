export const formatCurrency = (value: number | string, currency = 'INR'): string => {
  const numValue = typeof value === 'string' ? parseFloat(value) : value;
  if (isNaN(numValue)) return '0.00';

  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: currency,
    minimumFractionDigits: 2,
    maximumFractionDigits: 4,
  }).format(numValue);
};

export const formatDateTime = (isoString: string | null): string => {
  if (!isoString) return '-';
  try {
    const date = new Date(isoString);
    return new Intl.DateTimeFormat('en-IN', {
      day: '2-digit',
      month: 'short',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
      hour12: true,
    }).format(date);
  } catch (e) {
    return isoString;
  }
};

export const truncateId = (id: string | null, start = 8, end = 6): string => {
  if (!id) return '';
  if (id.length <= start + end) return id;
  return `${id.substring(0, start)}...${id.substring(id.length - end)}`;
};
