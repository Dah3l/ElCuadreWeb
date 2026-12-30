import { useState, useEffect, createContext, useContext } from 'react';
import { supabase, getErrorMessage } from './lib/supabase';
import type { Session } from '@supabase/supabase-js';
import { ToastProvider } from './components/Toast';
import { LayoutDashboard, ShoppingCart, Landmark, BookOpen, Receipt, Package, BarChart3, Settings, MoreHorizontal, LogOut, Moon, Sun, X } from 'lucide-react';
import type { LucideIcon } from 'lucide-react';
import HoyScreen from './screens/HoyScreen';
import VentasScreen from './screens/VentasScreen';
import InventarioScreen from './screens/InventarioScreen';
import GastosScreen from './screens/GastosScreen';
import CajaScreen from './screens/CajaScreen';
import FiadosScreen from './screens/FiadosScreen';
import ReportesScreen from './screens/ReportesScreen';
import AjustesScreen from './screens/AjustesScreen';

// Context
interface AppContextType {
  session: Session | null;
  darkMode: boolean;
  toggleDarkMode: () => void;
  storeName: string;
  exchangeRate: number;
  refreshSettings: () => Promise<void>;
  navigateTo: (tab: Tab) => void;
  userName: string;
  userEmail: string;
  settingsLoaded: boolean;
}
export const AppContext = createContext<AppContextType>({} as AppContextType);
export const useApp = () => useContext(AppContext);

export type Tab = 'hoy' | 'ventas' | 'gastos' | 'inventario' | 'caja' | 'fiados' | 'reportes' | 'ajustes';

// Navegación: 4 pestañas principales + "Más" (evita una barra de 8 botones con scroll)
const PRIMARY_TABS: { id: Tab; label: string; icon: LucideIcon }[] = [
  { id: 'hoy', label: 'Hoy', icon: LayoutDashboard },
  { id: 'ventas', label: 'Ventas', icon: ShoppingCart },
  { id: 'caja', label: 'Caja', icon: Landmark },
  { id: 'fiados', label: 'Fiados', icon: BookOpen },
];

const MORE_TABS: { id: Tab; label: string; icon: LucideIcon }[] = [
  { id: 'gastos', label: 'Gastos', icon: Receipt },
  { id: 'inventario', label: 'Inventario', icon: Package },
  { id: 'reportes', label: 'Reportes', icon: BarChart3 },
  { id: 'ajustes', label: 'Ajustes', icon: Settings },
];

function AuthScreen() {
  const [isLogin, setIsLogin] = useState(true);
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setError('');
    setSuccess('');

    if (isLogin) {
      const { error } = await supabase.auth.signInWithPassword({ email, password });
      if (error) setError(getErrorMessage(error));
    } else {
      const { error } = await supabase.auth.signUp({ email, password });
      if (error) setError(getErrorMessage(error));
      else setSuccess('¡Registro exitoso! Revisa tu email para confirmar.');
    }
    setLoading(false);
  };

  return (
    <div className="min-h-screen flex items-center justify-center bg-gradient-to-br from-blue-900 to-blue-700 p-4">
      <div className="w-full max-w-sm animate-slide-up">
        <div className="text-center mb-8">
          <div className="text-5xl mb-3">🧮</div>
          <h1 className="text-3xl font-bold text-white">El Cuadre</h1>
          <p className="text-blue-200 mt-1">Control de finanzas para tu negocio</p>
        </div>

        <form onSubmit={handleSubmit} className="bg-white dark:bg-gray-800 rounded-2xl p-6 shadow-xl">
          <h2 className="text-xl font-semibold text-gray-800 dark:text-white mb-4">
            {isLogin ? 'Iniciar Sesión' : 'Crear Cuenta'}
          </h2>

          {error && (
            <div className="bg-red-50 border border-red-200 text-red-700 px-3 py-2 rounded-lg mb-3 text-sm">
              ⚠️ {error}
            </div>
          )}
          {success && (
            <div className="bg-green-50 border border-green-200 text-green-700 px-3 py-2 rounded-lg mb-3 text-sm">
              ✅ {success}
            </div>
          )}

          <div className="space-y-3">
            <div>
              <label className="block text-sm font-medium text-gray-600 dark:text-gray-300 mb-1">Email</label>
              <input
                type="email"
                value={email}
                onChange={e => setEmail(e.target.value)}
                className="w-full px-3 py-2.5 border border-gray-300 rounded-lg focus:ring-2 focus:ring-blue-500 focus:border-transparent outline-none dark:bg-gray-700 dark:border-gray-600 dark:text-white"
                placeholder="tu@email.com"
                required
              />
            </div>
            <div>
              <label className="block text-sm font-medium text-gray-600 dark:text-gray-300 mb-1">Contraseña</label>
              <input
                type="password"
                value={password}
                onChange={e => setPassword(e.target.value)}
                className="w-full px-3 py-2.5 border border-gray-300 rounded-lg focus:ring-2 focus:ring-blue-500 focus:border-transparent outline-none dark:bg-gray-700 dark:border-gray-600 dark:text-white"
                placeholder="Mínimo 6 caracteres"
                required
                minLength={6}
              />
            </div>
          </div>

          <button
            type="submit"
            disabled={loading}
            className="w-full mt-5 bg-blue-600 hover:bg-blue-700 text-white font-semibold py-2.5 rounded-lg transition-colors disabled:opacity-50"
          >
            {loading ? 'Cargando...' : isLogin ? 'Entrar' : 'Registrarse'}
          </button>

          <button
            type="button"
            onClick={() => { setIsLogin(!isLogin); setError(''); setSuccess(''); }}
            className="w-full mt-3 text-blue-600 dark:text-blue-400 text-sm font-medium hover:underline"
          >
            {isLogin ? '¿No tienes cuenta? Regístrate' : '¿Ya tienes cuenta? Inicia sesión'}
          </button>
        </form>
      </div>
    </div>
  );
}

export default function App() {
  const [session, setSession] = useState<Session | null>(null);
  const [loading, setLoading] = useState(true);
  const [settingsLoaded, setSettingsLoaded] = useState(false);
  const [activeTab, setActiveTab] = useState<Tab>('hoy');
  const [darkMode, setDarkMode] = useState(() => localStorage.getItem('darkMode') === 'true');
  const [storeName, setStoreName] = useState('Mi Negocio');
  const [exchangeRate, setExchangeRate] = useState(120);
  const [dbError, setDbError] = useState<string | null>(null);
  const [userName, setUserName] = useState('');
  const [userEmail, setUserEmail] = useState('');
  const [moreOpen, setMoreOpen] = useState(false);

  // Cargar settings y garantizar que estén disponibles antes de quitar loading
  const loadSettings = async (userId: string) => {
    try {
      const { data, error } = await supabase
        .from('settings')
        .select('*')
        .eq('user_id', userId)
        .maybeSingle();
      if (error) {
        console.error('Error cargando settings:', error);
      }
      if (data) {
        setStoreName(data.store_name || 'Mi Negocio');
        setExchangeRate(data.exchange_rate || 120);
        setUserName(data.user_name || '');
      } else {
        // Reset a valores por defecto si no hay settings
        setStoreName('Mi Negocio');
        setExchangeRate(120);
        setUserName('');
      }
    } catch (err) {
      console.error('Error en loadSettings:', err);
    }
    setSettingsLoaded(true);
  };

  const refreshSettings = async () => {
    if (!session) return;
    await loadSettings(session.user.id);
  };

  useEffect(() => {
    const initApp = async () => {
      try {
        // Verificar conexión a Supabase
        const { error: dbCheckError } = await supabase.from('settings').select('count').limit(1);
        if (dbCheckError) {
          console.error('Error de base de datos:', dbCheckError);
          if (dbCheckError.message?.includes('does not exist') || dbCheckError.code === '42P01') {
            setDbError('Las tablas de la base de datos no existen. Ejecuta el archivo schema.sql en el SQL Editor de Supabase.');
          } else {
            setDbError(`Error de conexión: ${dbCheckError.message}`);
          }
          setLoading(false);
          return;
        }

        const { data: { session } } = await supabase.auth.getSession();
        setSession(session);
        if (session?.user) {
          setUserEmail(session.user.email || '');
          // CRÍTICO: Cargar settings ANTES de quitar loading para evitar race condition
          await loadSettings(session.user.id);
        }
      } catch (err) {
        console.error('Error inicializando app:', err);
        setDbError('Error de conexión con Supabase. Verifica tu configuración.');
      } finally {
        setLoading(false);
      }
    };

    initApp();
    
    const { data: { subscription } } = supabase.auth.onAuthStateChange(async (_event, session) => {
      setSession(session);
      if (session?.user) {
        setUserEmail(session.user.email || '');
        await loadSettings(session.user.id);
      } else {
        setUserEmail('');
        setUserName('');
        setStoreName('Mi Negocio');
        setExchangeRate(120);
        setSettingsLoaded(false);
      }
    });
    return () => subscription.unsubscribe();
  }, []);

  useEffect(() => {
    if (darkMode) document.documentElement.classList.add('dark');
    else document.documentElement.classList.remove('dark');
    localStorage.setItem('darkMode', String(darkMode));
  }, [darkMode]);

  const toggleDarkMode = () => setDarkMode(!darkMode);
  const navigateTo = (tab: Tab) => setActiveTab(tab);

  if (loading) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-gray-100 dark:bg-gray-900">
        <div className="text-center">
          <div className="text-4xl mb-2 animate-bounce">🧮</div>
          <p className="text-gray-500">Cargando...</p>
        </div>
      </div>
    );
  }

  if (dbError) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-gradient-to-br from-red-900 to-red-700 p-4">
        <div className="w-full max-w-md animate-slide-up">
          <div className="text-center mb-6">
            <div className="text-5xl mb-3">🚫</div>
            <h1 className="text-2xl font-bold text-white">Error de Configuración</h1>
          </div>
          <div className="bg-white rounded-2xl p-6 shadow-xl">
            <div className="bg-red-50 border border-red-200 text-red-700 px-4 py-3 rounded-lg mb-4 text-sm">
              <p className="font-semibold mb-1">⚠️ {dbError}</p>
            </div>
            <div className="space-y-3 text-sm text-gray-600">
              <p className="font-semibold">Pasos para solucionar:</p>
              <ol className="list-decimal list-inside space-y-1">
                <li>Ve a tu proyecto en Supabase</li>
                <li>Abre el <strong>SQL Editor</strong></li>
                <li>Crea una nueva consulta</li>
                <li>Copia y pega el contenido de <code className="bg-gray-100 px-1 rounded">schema.sql</code></li>
                <li>Haz clic en <strong>Run</strong></li>
              </ol>
            </div>
            <button
              onClick={() => window.location.reload()}
              className="w-full mt-4 bg-blue-600 hover:bg-blue-700 text-white font-semibold py-2.5 rounded-lg transition-colors"
            >
              Recargar página
            </button>
          </div>
        </div>
      </div>
    );
  }

  if (!session) return <AuthScreen />;

  const renderScreen = () => {
    switch (activeTab) {
      case 'hoy': return <HoyScreen />;
      case 'ventas': return <VentasScreen />;
      case 'inventario': return <InventarioScreen />;
      case 'gastos': return <GastosScreen />;
      case 'caja': return <CajaScreen />;
      case 'fiados': return <FiadosScreen />;
      case 'reportes': return <ReportesScreen />;
      case 'ajustes': return <AjustesScreen />;
    }
  };

  return (
    <AppContext.Provider value={{ session, darkMode, toggleDarkMode, storeName, exchangeRate, refreshSettings, navigateTo, userName, userEmail, settingsLoaded }}>
      <ToastProvider>
        <div className={`min-h-screen ${darkMode ? 'dark bg-gray-900' : 'bg-gray-50'}`}>
          <div className="mx-auto max-w-2xl min-h-screen flex flex-col">
            {/* Header */}
            <header className="sticky top-0 z-40 bg-gradient-to-r from-blue-700 to-blue-600 dark:from-gray-800 dark:to-gray-800 text-white px-4 py-3 flex items-center justify-between shrink-0 shadow-md">
              <div className="min-w-0">
                <h1 className="text-lg font-bold text-white truncate">{storeName}</h1>
                <p className="text-blue-100 dark:text-gray-400 text-xs truncate">
                  {userName || userEmail}
                </p>
              </div>
              <div className="flex items-center gap-1 shrink-0">
                <button
                  onClick={toggleDarkMode}
                  aria-label={darkMode ? 'Activar modo claro' : 'Activar modo oscuro'}
                  className="p-2 rounded-lg hover:bg-white/10 transition-colors"
                >
                  {darkMode ? <Sun size={18} /> : <Moon size={18} />}
                </button>
                <button
                  onClick={() => supabase.auth.signOut()}
                  aria-label="Cerrar sesión"
                  className="p-2 rounded-lg hover:bg-white/10 transition-colors"
                >
                  <LogOut size={18} />
                </button>
              </div>
            </header>

            {/* Content */}
            <main className="flex-1 overflow-y-auto p-4 pb-28">
              {settingsLoaded ? renderScreen() : (
                <div className="text-center py-8 text-gray-500">Cargando configuración...</div>
              )}
            </main>

            {/* Menú "Más" */}
            {moreOpen && (
              <div className="fixed inset-0 z-40 flex items-end bg-black/40 animate-fade-in" onClick={() => setMoreOpen(false)}>
                <div
                  className="w-full bg-white dark:bg-gray-800 rounded-t-2xl p-4 pb-8 shadow-2xl animate-slide-up"
                  onClick={e => e.stopPropagation()}
                >
                  <div className="flex items-center justify-between mb-3">
                    <h2 className="font-semibold text-gray-800 dark:text-white">Más opciones</h2>
                    <button onClick={() => setMoreOpen(false)} aria-label="Cerrar menú" className="p-1 text-gray-500 dark:text-gray-400">
                      <X size={20} />
                    </button>
                  </div>
                  <div className="grid grid-cols-4 gap-3">
                    {MORE_TABS.map(tab => {
                      const Icon = tab.icon;
                      const active = activeTab === tab.id;
                      return (
                        <button
                          key={tab.id}
                          onClick={() => { setActiveTab(tab.id); setMoreOpen(false); }}
                          className={`flex flex-col items-center gap-1.5 py-3 rounded-xl text-xs font-medium transition-colors ${
                            active
                              ? 'bg-blue-50 text-blue-600 dark:bg-blue-900/40 dark:text-blue-300'
                              : 'text-gray-600 hover:bg-gray-50 dark:text-gray-300 dark:hover:bg-gray-700'
                          }`}
                        >
                          <Icon size={22} strokeWidth={active ? 2.5 : 2} />
                          {tab.label}
                        </button>
                      );
                    })}
                  </div>
                </div>
              </div>
            )}

            {/* Navegación inferior */}
            <nav
              className="fixed bottom-0 left-0 right-0 bg-white/95 dark:bg-gray-800/95 backdrop-blur border-t border-gray-200 dark:border-gray-700 shadow-[0_-4px_16px_rgba(0,0,0,0.05)] z-30"
              style={{ paddingBottom: 'env(safe-area-inset-bottom)' }}
            >
              <div className="mx-auto max-w-2xl grid grid-cols-5 px-2">
                {PRIMARY_TABS.map(tab => {
                  const Icon = tab.icon;
                  const active = activeTab === tab.id;
                  return (
                    <button
                      key={tab.id}
                      onClick={() => { setActiveTab(tab.id); setMoreOpen(false); }}
                      className={`flex flex-col items-center gap-0.5 py-2 text-[11px] transition-colors ${
                        active ? 'text-blue-600 dark:text-blue-400 font-semibold' : 'text-gray-500 dark:text-gray-400'
                      }`}
                    >
                      <span className={`px-4 py-1 rounded-full transition-colors ${active ? 'bg-blue-100 dark:bg-blue-900/50' : ''}`}>
                        <Icon size={20} strokeWidth={active ? 2.5 : 2} />
                      </span>
                      {tab.label}
                    </button>
                  );
                })}
                <button
                  onClick={() => setMoreOpen(true)}
                  className={`flex flex-col items-center gap-0.5 py-2 text-[11px] transition-colors ${
                    MORE_TABS.some(t => t.id === activeTab) ? 'text-blue-600 dark:text-blue-400 font-semibold' : 'text-gray-500 dark:text-gray-400'
                  }`}
                >
                  <span className={`px-4 py-1 rounded-full transition-colors ${MORE_TABS.some(t => t.id === activeTab) ? 'bg-blue-100 dark:bg-blue-900/50' : ''}`}>
                    <MoreHorizontal size={20} />
                  </span>
                  Más
                </button>
              </div>
            </nav>
          </div>
        </div>
      </ToastProvider>
    </AppContext.Provider>
  );
}
