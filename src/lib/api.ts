import type {
  CartCalculation,
  CartItem,
  Category,
  DashboardKPIs,
  Order,
  OrderStatus,
  PaymentMethod,
  Product,
  User,
} from '../types';

const defaultApiUrl =
  typeof window !== 'undefined' && window.location.hostname.endsWith('.onrender.com')
    ? 'https://mercado-trust-backend.onrender.com'
    : 'http://localhost:8080';

const rawApiUrl = (
  import.meta.env.VITE_API_URL || defaultApiUrl
).replace(/\/+$/, '');
export const API_BASE_URL = /^https?:\/\//i.test(rawApiUrl)
  ? rawApiUrl
  : `https://${rawApiUrl}`;

const TOKEN_KEY = 'mt_jwt_token';

let unauthorizedHandler: (() => void) | null = null;

export function setOnUnauthorized(handler: (() => void) | null): void {
  unauthorizedHandler = handler;
}

export function getStoredToken(): string | null {
  try {
    return sessionStorage.getItem(TOKEN_KEY);
  } catch {
    return null;
  }
}

export function setStoredToken(token: string | null): void {
  try {
    if (token) {
      sessionStorage.setItem(TOKEN_KEY, token);
    } else {
      sessionStorage.removeItem(TOKEN_KEY);
    }
  } catch {
    // ignore storage errors
  }
}

export class ApiError extends Error {
  status: number;
  validaciones?: Record<string, string>;
  constructor(
    status: number,
    message: string,
    validaciones?: Record<string, string>
  ) {
    super(message);
    this.status = status;
    this.validaciones = validaciones;
  }
}

interface RawErrorBody {
  mensaje?: string;
  message?: string;
  error?: string;
  validaciones?: Record<string, string>;
}

function buildErrorMessage(status: number, raw: RawErrorBody): string {
  const validaciones = raw.validaciones;
  if (validaciones && typeof validaciones === 'object') {
    const msgs = Object.values(validaciones).filter(Boolean);
    if (msgs.length > 0) {
      return msgs.join(' · ');
    }
  }
  return (
    raw.mensaje ||
    raw.message ||
    (raw.error && raw.error !== 'Bad Request' && raw.error !== 'Conflict'
      ? raw.error
      : '') ||
    `Error de solicitud (${status})`
  );
}

async function request<T>(
  path: string,
  options: RequestInit = {}
): Promise<T> {
  const token = getStoredToken();
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    ...(options.headers as Record<string, string> | undefined),
  };
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }

  const url = path.startsWith('http') ? path : `${API_BASE_URL}${path}`;
  const res = await fetch(url, { ...options, headers });
  const text = await res.text();
  let data: unknown = {};
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      data = {};
    }
  }

  if (!res.ok) {
    const raw = (data ?? {}) as RawErrorBody;
    if (
      res.status === 401 &&
      token &&
      !path.includes('/api/auth/login') &&
      !path.includes('/api/auth/register')
    ) {
      setStoredToken(null);
      unauthorizedHandler?.();
    }
    throw new ApiError(res.status, buildErrorMessage(res.status, raw), raw.validaciones);
  }
  return data as T;
}

function mapUser(raw: Record<string, unknown>): User {
  return {
    id: Number(raw.id),
    rol: (String(raw.rol || 'CLIENTE').toUpperCase() === 'ADMIN'
      ? 'ADMIN'
      : 'CLIENTE') as User['rol'],
    nombresCompletos: String(raw.nombresCompletos ?? ''),
    correo: String(raw.correo ?? ''),
    telefono: String(raw.telefono ?? ''),
    direccionEnvio: String(raw.direccionEnvio ?? ''),
    aceptaPoliticaDatos:
      raw.aceptaPoliticaDatos !== undefined
        ? Boolean(raw.aceptaPoliticaDatos)
        : true,
    estado: (String(raw.estado || 'ACTIVO').toUpperCase()) as User['estado'],
    fechaRegistro: String(raw.fechaRegistro ?? raw.createdAt ?? new Date().toISOString()),
  };
}

function mapProduct(raw: Record<string, unknown>): Product {
  return {
    id: Number(raw.id),
    categoriaId: Number(raw.categoriaId),
    categoriaNombre: raw.categoriaNombre ? String(raw.categoriaNombre) : undefined,
    sku: String(raw.sku ?? ''),
    nombre: String(raw.nombre ?? ''),
    descripcion: String(raw.descripcion ?? ''),
    precio: Number(raw.precio ?? 0),
    stock: Number(raw.stock ?? 0),
    imagenUrl: String(raw.imagenUrl ?? ''),
    estado: String(raw.estado ?? 'ACTIVO') as Product['estado'],
  };
}

function mapOrder(raw: Record<string, unknown>): Order {
  const rawItems = Array.isArray(raw.items)
    ? raw.items
    : Array.isArray(raw.detalles)
    ? raw.detalles
    : [];

  return {
    id: Number(raw.id),
    codigoOrden: String(raw.codigoOrden ?? ''),
    usuarioId: Number(raw.usuarioId ?? 0),
    clienteNombre: raw.clienteNombre ? String(raw.clienteNombre) : undefined,
    clienteCorreo: raw.clienteCorreo ? String(raw.clienteCorreo) : undefined,
    fechaPedido: String(raw.fechaPedido ?? raw.createdAt ?? ''),
    direccionEntrega: String(raw.direccionEntrega ?? ''),
    telefonoContacto: String(raw.telefonoContacto ?? ''),
    metodoPago: String(raw.metodoPago ?? 'CONTRAENTREGA') as PaymentMethod,
    subtotal: Number(raw.subtotal ?? 0),
    impuestos: Number(raw.impuestos ?? 0),
    costoEnvio: Number(raw.costoEnvio ?? 0),
    total: Number(raw.total ?? 0),
    estado: String(raw.estado ?? 'PENDIENTE') as OrderStatus,
    items: rawItems.map((it: Record<string, unknown>) => ({
      id: Number(it.id ?? 0),
      pedidoId: Number(it.pedidoId ?? raw.id ?? 0),
      productoId: Number(it.productoId ?? 0),
      productoNombre: String(it.productoNombre ?? ''),
      productoSku: String(it.productoSku ?? ''),
      productoImagenUrl: String(it.productoImagenUrl ?? ''),
      cantidad: Number(it.cantidad ?? 0),
      precioUnitarioHistorico: Number(it.precioUnitarioHistorico ?? 0),
      subtotalLinea: Number(it.subtotalLinea ?? 0),
    })),
  };
}

export const api = {
  // Auth
  login: async (correo: string, password: string) => {
    const raw = await request<Record<string, unknown>>('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ correo, password }),
    });
    return {
      token: String(raw.token ?? ''),
      usuario: mapUser(raw),
    };
  },

  register: async (payload: {
    nombresCompletos: string;
    correo: string;
    password: string;
    telefono: string;
    direccionEnvio: string;
    aceptaPoliticaDatos: boolean;
  }) => {
    const raw = await request<Record<string, unknown>>('/api/auth/register', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    return {
      token: String(raw.token ?? ''),
      usuario: mapUser(raw),
    };
  },

  me: async () => {
    const raw = await request<Record<string, unknown>>('/api/clientes/perfil');
    return { usuario: mapUser(raw) };
  },

  forgotPassword: (email: string) =>
    request<{ mensaje: string; demoCode: string }>('/api/auth/forgot-password', {
      method: 'POST',
      body: JSON.stringify({ email }),
    }),

  resetPassword: (email: string, code: string, newPassword: string) =>
    request<{ mensaje: string }>('/api/auth/reset-password', {
      method: 'POST',
      body: JSON.stringify({ email, code, newPassword }),
    }),

  updateProfile: async (payload: {
    nombresCompletos: string;
    telefono: string;
    direccionEnvio: string;
    passwordActual?: string;
    passwordNueva?: string;
  }) => {
    const raw = await request<Record<string, unknown>>('/api/clientes/perfil', {
      method: 'PUT',
      body: JSON.stringify(payload),
    });
    return { usuario: mapUser(raw) };
  },

  // Catalog
  getPublicCategories: async () => {
    const list = await request<Category[]>('/api/productos/categorias');
    return { categorias: Array.isArray(list) ? list : [] };
  },

  getPublicProducts: async (params?: {
    q?: string;
    categoriaId?: number | null;
    sort?: string;
  }) => {
    const sp = new URLSearchParams();
    if (params?.q) sp.set('q', params.q);
    if (params?.categoriaId) sp.set('categoriaId', String(params.categoriaId));
    if (params?.sort) sp.set('sort', params.sort);
    const qs = sp.toString();
    const list = await request<Array<Record<string, unknown>>>(
      `/api/productos${qs ? `?${qs}` : ''}`
    );
    return {
      productos: Array.isArray(list) ? list.map(mapProduct) : [],
    };
  },

  getPublicProduct: async (id: number) => {
    const raw = await request<Record<string, unknown>>(`/api/productos/${id}`);
    return { producto: mapProduct(raw) };
  },

  // Cart & Checkout
  calculateCart: async (items: CartItem[]): Promise<CartCalculation> => {
    const raw = await request<Record<string, unknown>>('/api/carrito/calcular', {
      method: 'POST',
      body: JSON.stringify(items),
    });
    const rawItems = Array.isArray(raw.items) ? raw.items : [];
    return {
      items: rawItems.map((it: Record<string, unknown>) => {
        const cantidadSolicitada = Number(it.cantidadSolicitada ?? it.cantidad ?? 0);
        const stockDisponible = Number(it.stockDisponible ?? 0);
        const disponible = Boolean(
          it.disponible !== undefined ? it.disponible : it.tieneStockSuficiente
        );
        return {
          productoId: Number(it.productoId),
          sku: String(it.sku ?? ''),
          nombre: String(it.nombre ?? 'Producto no disponible'),
          imagenUrl: String(it.imagenUrl ?? ''),
          precioUnitario: Number(it.precioUnitario ?? 0),
          cantidadSolicitada,
          cantidadAplicada: disponible
            ? cantidadSolicitada
            : Math.min(cantidadSolicitada, stockDisponible),
          stockDisponible,
          subtotalLinea: Number(it.subtotalLinea ?? 0),
          disponible,
          advertencia: it.advertencia ? String(it.advertencia) : undefined,
        };
      }),
      subtotal: Number(raw.subtotal ?? 0),
      impuestos: Number(raw.impuestos ?? 0),
      costoEnvio: Number(raw.costoEnvio ?? 0),
      umbralEnvioGratis: Number(raw.umbralEnvioGratis ?? 150000),
      total: Number(raw.total ?? 0),
      tieneProblemasStock: Boolean(raw.tieneProblemasStock),
    };
  },

  checkout: async (payload: {
    items: CartItem[];
    direccionEntrega: string;
    telefonoContacto: string;
    metodoPago: PaymentMethod;
  }) => {
    const raw = await request<Record<string, unknown>>('/api/ordenes', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    return { pedido: mapOrder(raw) };
  },

  getMyOrders: async () => {
    const list = await request<Array<Record<string, unknown>>>(
      '/api/ordenes/mis-ordenes'
    );
    return { pedidos: Array.isArray(list) ? list.map(mapOrder) : [] };
  },

  getReceipt: async (orderId: number) => {
    const raw = await request<Record<string, unknown>>(`/api/ordenes/${orderId}`);
    return { pedido: mapOrder(raw) };
  },

  cancelMyOrder: async (orderId: number) => {
    const raw = await request<Record<string, unknown>>(
      `/api/ordenes/${orderId}/cancelar`,
      { method: 'PATCH' }
    );
    return { pedido: mapOrder(raw) };
  },

  // Admin
  adminGetKPIs: (desde?: string, hasta?: string) => {
    const sp = new URLSearchParams();
    if (desde) sp.set('desde', desde);
    if (hasta) sp.set('hasta', hasta);
    const qs = sp.toString();
    return request<DashboardKPIs>(
      `/api/admin/dashboard/kpis${qs ? `?${qs}` : ''}`
    );
  },

  adminGetOrders: async (estado?: string) => {
    const list = await request<Array<Record<string, unknown>>>(
      `/api/admin/ordenes${
        estado && estado !== 'TODOS' ? `?estado=${encodeURIComponent(estado)}` : ''
      }`
    );
    return { pedidos: Array.isArray(list) ? list.map(mapOrder) : [] };
  },

  adminUpdateOrderStatus: async (orderId: number, estado: OrderStatus) => {
    const raw = await request<Record<string, unknown>>(
      `/api/admin/ordenes/${orderId}/estado`,
      {
        method: 'PATCH',
        body: JSON.stringify({ estado }),
      }
    );
    return { pedido: mapOrder(raw) };
  },

  adminGetProducts: async () => {
    const list = await request<Array<Record<string, unknown>>>(
      '/api/admin/productos'
    );
    return { productos: Array.isArray(list) ? list.map(mapProduct) : [] };
  },

  adminCreateProduct: async (payload: Omit<Product, 'id' | 'categoriaNombre'>) => {
    const raw = await request<Record<string, unknown>>('/api/productos', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    return { producto: mapProduct(raw) };
  },

  adminUpdateProduct: async (
    id: number,
    payload: Omit<Product, 'id' | 'categoriaNombre'>
  ) => {
    const raw = await request<Record<string, unknown>>(`/api/productos/${id}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    });
    return { producto: mapProduct(raw) };
  },

  adminUploadImage: (filename: string, dataUrl: string) =>
    request<{ imagenUrl: string }>('/api/admin/upload', {
      method: 'POST',
      body: JSON.stringify({ filename, dataUrl }),
    }),

  adminGetCategories: async () => {
    const list = await request<Array<Category & { totalProductos: number }>>(
      '/api/admin/categorias'
    );
    return { categorias: Array.isArray(list) ? list : [] };
  },

  adminCreateCategory: async (payload: Omit<Category, 'id'>) => {
    const categoria = await request<Category & { totalProductos: number }>(
      '/api/admin/categorias',
      {
        method: 'POST',
        body: JSON.stringify(payload),
      }
    );
    return { categoria };
  },

  adminUpdateCategory: async (id: number, payload: Omit<Category, 'id'>) => {
    const categoria = await request<Category & { totalProductos: number }>(
      `/api/admin/categorias/${id}`,
      {
        method: 'PUT',
        body: JSON.stringify(payload),
      }
    );
    return { categoria };
  },

  adminDeleteCategory: (id: number) =>
    request<{ ok: boolean }>(`/api/admin/categorias/${id}`, {
      method: 'DELETE',
    }),
};
