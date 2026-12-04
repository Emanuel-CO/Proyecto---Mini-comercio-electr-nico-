import { useEffect, useId, useState, type FormEvent } from 'react';
import { Eye, EyeOff, Loader2, ShieldCheck, X } from 'lucide-react';
import { api, ApiError, setStoredToken } from '../lib/api';
import type { User } from '../types';

interface AuthPanelProps {
  initialMode?: 'login' | 'register';
  onSuccess: (user: User) => void;
  onClose?: () => void;
  embedded?: boolean;
}

const EMAIL_REGEX = /^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;

export function AuthPanel({
  initialMode = 'login',
  onSuccess,
  onClose,
  embedded = false,
}: AuthPanelProps) {
  const [mode, setMode] = useState<'login' | 'register'>(initialMode);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [showPass, setShowPass] = useState(false);

  // Login fields
  const [correo, setCorreo] = useState('');
  const [password, setPassword] = useState('');

  // Register extra fields
  const [nombresCompletos, setNombresCompletos] = useState('');
  const [telefono, setTelefono] = useState('');
  const [direccionEnvio, setDireccionEnvio] = useState('');
  const [aceptaPoliticaDatos, setAceptaPoliticaDatos] = useState(false);

  const uid = useId();

  useEffect(() => {
    if (embedded || !onClose) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [embedded, onClose]);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);

    const cleanEmail = correo.trim().toLowerCase();
    if (!EMAIL_REGEX.test(cleanEmail)) {
      setError('Ingresa un correo electrónico válido (ej. nombre@correo.co).');
      return;
    }

    if (mode === 'login') {
      if (!password) {
        setError('Ingresa tu contraseña para iniciar sesión.');
        return;
      }
      setLoading(true);
      try {
        const res = await api.login(cleanEmail, password);
        setStoredToken(res.token);
        onSuccess(res.usuario);
      } catch (err) {
        setError(
          err instanceof ApiError
            ? err.message
            : 'No fue posible conectar con el servidor.'
        );
      } finally {
        setLoading(false);
      }
      return;
    }

    // Validaciones cliente para registro
    if (nombresCompletos.trim().length < 3) {
      setError('Ingresa tus nombres y apellidos completos.');
      return;
    }
    if (password.length < 8) {
      setError('La contraseña debe tener al menos 8 caracteres.');
      return;
    }
    if (telefono.trim().length < 7) {
      setError('Ingresa un número de teléfono celular válido.');
      return;
    }
    if (direccionEnvio.trim().length < 5) {
      setError('Ingresa una dirección de envío completa.');
      return;
    }
    if (!aceptaPoliticaDatos) {
      setError(
        'Debes aceptar el tratamiento de datos personales conforme a la Ley 1581 de 2012.'
      );
      return;
    }

    setLoading(true);
    try {
      const res = await api.register({
        nombresCompletos: nombresCompletos.trim(),
        correo: cleanEmail,
        password,
        telefono: telefono.trim(),
        direccionEnvio: direccionEnvio.trim(),
        aceptaPoliticaDatos,
      });
      setStoredToken(res.token);
      onSuccess(res.usuario);
    } catch (err) {
      setError(
        err instanceof ApiError
          ? err.message
          : 'No fue posible conectar con el servidor.'
      );
    } finally {
      setLoading(false);
    }
  };

  const fillDemo = (role: 'CLIENTE' | 'ADMIN') => {
    setMode('login');
    setError(null);
    if (role === 'ADMIN') {
      setCorreo('admin@mercadotrust.co');
      setPassword('Admin1234!');
    } else {
      setCorreo('camila.rojas@correo.co');
      setPassword('Cliente1234!');
    }
  };

  const content = (
    <div
      className={
        embedded
          ? ''
          : 'bg-white rounded-2xl border border-[#E2E8F0] w-full max-w-md max-h-[90dvh] overflow-y-auto overscroll-contain shadow-xl'
      }
      onClick={(e) => e.stopPropagation()}
    >
      {!embedded && (
        <div className="px-5 sm:px-6 py-4 sm:py-5 border-b border-[#E2E8F0] flex items-center justify-between gap-3 sticky top-0 bg-white z-10">
          <div className="min-w-0">
            <h2 id={`${uid}-title`} className="text-lg font-bold text-[#0F172A]">
              {mode === 'login' ? 'Iniciar sesión' : 'Crear cuenta de cliente'}
            </h2>
            <p className="text-xs text-[#64748B] mt-0.5">
              Acceso protegido con cifrado y control de roles
            </p>
          </div>
          {onClose && (
            <button
              type="button"
              onClick={onClose}
              aria-label="Cerrar"
              className="min-w-[44px] min-h-[44px] flex items-center justify-center rounded-lg text-[#64748B] hover:text-[#0F172A] hover:bg-[#F1F5F9] transition-colors cursor-pointer shrink-0"
            >
              <X className="w-5 h-5" aria-hidden="true" />
            </button>
          )}
        </div>
      )}

      <div className={embedded ? '' : 'p-5 sm:p-6'}>
        {/* Segmented mode switch */}
        <div className="grid grid-cols-2 gap-1.5 p-1.5 bg-[#f2f4f5] rounded-xl mb-5 border border-[#ebebeb]">
          <button
            type="button"
            onClick={() => {
              setMode('login');
              setError(null);
            }}
            className={`min-h-[44px] py-2 text-sm font-bold rounded-lg transition-all cursor-pointer ${
              mode === 'login'
                ? 'bg-white text-[#5433eb] shadow-sm border border-[#ebebeb]'
                : 'text-[#787574] hover:text-[#000000]'
            }`}
          >
            Iniciar sesión
          </button>
          <button
            type="button"
            onClick={() => {
              setMode('register');
              setError(null);
            }}
            className={`min-h-[44px] py-2 text-sm font-bold rounded-lg transition-all cursor-pointer ${
              mode === 'register'
                ? 'bg-white text-[#5433eb] shadow-sm border border-[#ebebeb]'
                : 'text-[#787574] hover:text-[#000000]'
            }`}
          >
            Registrarme
          </button>
        </div>

        {error && (
          <div
            role="alert"
            aria-live="assertive"
            className="mb-4 px-3.5 py-2.5 rounded-lg bg-[#FEE2E2] border border-[#FECACA] text-[#991B1B] text-xs font-medium"
          >
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4" noValidate>
          {mode === 'register' && (
            <div>
              <label
                htmlFor={`${uid}-name`}
                className="block text-xs font-semibold text-[#0F172A] mb-1.5"
              >
                Nombres y apellidos *
              </label>
              <input
                id={`${uid}-name`}
                name="name"
                type="text"
                required
                autoComplete="name"
                value={nombresCompletos}
                onChange={(e) => setNombresCompletos(e.target.value)}
                placeholder="Ej. Camila Rojas Trujillo"
                className="w-full min-h-[48px] px-3.5 rounded-lg border border-[#CBD5E1] bg-white text-base sm:text-sm text-[#0F172A] focus:outline-none focus:border-[#5433eb] focus:ring-3 focus:ring-[#5433eb]/15"
              />
            </div>
          )}

          <div>
            <label
              htmlFor={`${uid}-email`}
              className="block text-xs font-semibold text-[#0F172A] mb-1.5"
            >
              Correo electrónico *
            </label>
            <input
              id={`${uid}-email`}
              name="email"
              type="email"
              required
              autoComplete="email"
              autoCorrect="off"
              autoCapitalize="none"
              spellCheck={false}
              value={correo}
              onChange={(e) => setCorreo(e.target.value)}
              placeholder="nombre@correo.co"
              className="w-full min-h-[48px] px-3.5 rounded-lg border border-[#CBD5E1] bg-white text-base sm:text-sm text-[#0F172A] focus:outline-none focus:border-[#5433eb] focus:ring-3 focus:ring-[#5433eb]/15"
            />
          </div>

          <div>
            <label
              htmlFor={`${uid}-password`}
              className="block text-xs font-semibold text-[#0F172A] mb-1.5"
            >
              Contraseña *
            </label>
            <div className="relative">
              <input
                id={`${uid}-password`}
                name="password"
                type={showPass ? 'text' : 'password'}
                required
                autoComplete={mode === 'register' ? 'new-password' : 'current-password'}
                minLength={mode === 'register' ? 8 : undefined}
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder={
                  mode === 'register' ? 'Mínimo 8 caracteres' : '••••••••'
                }
                className="w-full min-h-[48px] pl-3.5 pr-12 rounded-lg border border-[#CBD5E1] bg-white text-base sm:text-sm text-[#0F172A] focus:outline-none focus:border-[#5433eb] focus:ring-3 focus:ring-[#5433eb]/15"
              />
              <button
                type="button"
                onClick={() => setShowPass((v) => !v)}
                aria-pressed={showPass}
                aria-label={showPass ? 'Ocultar contraseña' : 'Ver contraseña'}
                className="absolute right-1 top-1/2 -translate-y-1/2 min-w-[44px] min-h-[44px] flex items-center justify-center text-[#64748B] hover:text-[#0F172A] cursor-pointer"
              >
                {showPass ? (
                  <EyeOff className="w-4 h-4" aria-hidden="true" />
                ) : (
                  <Eye className="w-4 h-4" aria-hidden="true" />
                )}
              </button>
            </div>
          </div>

          {mode === 'register' && (
            <>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div>
                  <label
                    htmlFor={`${uid}-tel`}
                    className="block text-xs font-semibold text-[#0F172A] mb-1.5"
                  >
                    Teléfono celular *
                  </label>
                  <input
                    id={`${uid}-tel`}
                    name="tel"
                    type="tel"
                    required
                    autoComplete="tel"
                    inputMode="tel"
                    value={telefono}
                    onChange={(e) => setTelefono(e.target.value)}
                    placeholder="315 000 0000"
                    className="w-full min-h-[48px] px-3.5 rounded-lg border border-[#CBD5E1] bg-white text-base sm:text-sm text-[#0F172A] focus:outline-none focus:border-[#5433eb] focus:ring-3 focus:ring-[#5433eb]/15"
                  />
                </div>
                <div>
                  <label
                    htmlFor={`${uid}-address`}
                    className="block text-xs font-semibold text-[#0F172A] mb-1.5"
                  >
                    Dirección de envío *
                  </label>
                  <input
                    id={`${uid}-address`}
                    name="address"
                    type="text"
                    required
                    autoComplete="street-address"
                    value={direccionEnvio}
                    onChange={(e) => setDireccionEnvio(e.target.value)}
                    placeholder="Calle, barrio, ciudad"
                    className="w-full min-h-[48px] px-3.5 rounded-lg border border-[#CBD5E1] bg-white text-base sm:text-sm text-[#0F172A] focus:outline-none focus:border-[#5433eb] focus:ring-3 focus:ring-[#5433eb]/15"
                  />
                </div>
              </div>

              <label
                htmlFor={`${uid}-ley1581`}
                className="flex items-start gap-2.5 p-3 rounded-lg bg-[#F8FAFC] border border-[#E2E8F0] cursor-pointer min-h-[44px]"
              >
                <input
                  id={`${uid}-ley1581`}
                  type="checkbox"
                  checked={aceptaPoliticaDatos}
                  onChange={(e) => setAceptaPoliticaDatos(e.target.checked)}
                  className="mt-0.5 w-4 h-4 shrink-0 rounded border-[#CBD5E1] accent-[#5433eb]"
                />
                <span className="text-xs text-[#475569] leading-relaxed">
                  Autorizo el tratamiento de mis datos personales conforme a la{' '}
                  <strong className="text-[#0F172A]">Ley 1581 de 2012</strong> de
                  protección de datos en Colombia.
                </span>
              </label>
            </>
          )}

          <button
            type="submit"
            disabled={loading}
            className="w-full min-h-[48px] py-3 rounded-xl bg-[#5433eb] hover:bg-[#4524db] disabled:opacity-60 text-white text-base font-bold inline-flex items-center justify-center gap-2.5 shadow-md hover:shadow-lg active:scale-[0.99] transition-all cursor-pointer"
          >
            {loading && <Loader2 className="w-5 h-5 animate-spin" aria-hidden="true" />}
            <span>
              {mode === 'login' ? 'Ingresar a mi cuenta' : 'Crear cuenta y continuar'}
            </span>
          </button>
        </form>

        {/* Acceso rápido de prueba para sustentación */}
        <div className="mt-5 pt-4 border-t border-[#E2E8F0]">
          <div className="flex items-center gap-1.5 text-xs font-medium text-[#64748B] mb-2.5">
            <ShieldCheck className="w-3.5 h-3.5 text-[#059669]" aria-hidden="true" />
            <span>Cuentas de demostración rápida</span>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
            <button
              type="button"
              onClick={() => fillDemo('CLIENTE')}
              className="min-h-[44px] px-3 py-2 rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] hover:bg-[#F1F5F9] text-left transition-colors cursor-pointer"
            >
              <span className="block text-xs font-semibold text-[#0F172A]">
                Cliente Demo
              </span>
              <span className="block text-[11px] text-[#64748B] truncate">
                camila.rojas@correo.co
              </span>
            </button>
            <button
              type="button"
              onClick={() => fillDemo('ADMIN')}
              className="min-h-[44px] px-3 py-2 rounded-lg border border-[#E2E8F0] bg-[#F8FAFC] hover:bg-[#F1F5F9] text-left transition-colors cursor-pointer"
            >
              <span className="block text-xs font-semibold text-[#0F172A]">
                Administrador
              </span>
              <span className="block text-[11px] text-[#64748B] truncate">
                admin@mercadotrust.co
              </span>
            </button>
          </div>
        </div>
      </div>
    </div>
  );

  if (embedded) return content;

  return (
    <div
      className="fixed inset-0 z-50 bg-[#0F172A]/45 backdrop-blur-[2px] flex items-center justify-center p-3 sm:p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby={`${uid}-title`}
      onClick={onClose}
    >
      {content}
    </div>
  );
}
