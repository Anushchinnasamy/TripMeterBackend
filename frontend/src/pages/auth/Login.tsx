import { useEffect, useState, type FormEvent } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { AnimatePresence, motion } from "framer-motion";
import { AuthLayout } from "./AuthLayout";
import { Input, Label, FieldError } from "@/components/ui/Input";
import { Button } from "@/components/ui/Button";
import { useAuth } from "@/lib/auth/AuthContext";
import { ApiRequestError } from "@/lib/api/client";

export function LoginPage() {
  const { login, profile } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [success, setSuccess] = useState(false);

  const from = (location.state as { from?: string } | null)?.from ?? "/";

  // Hold on the success beat before handing off — navigating instantly would
  // cut the checkmark off before it reads as a confirmation.
  useEffect(() => {
    if (!success) return;
    const timer = setTimeout(() => navigate(from, { replace: true }), 900);
    return () => clearTimeout(timer);
  }, [success, navigate, from]);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      await login({ email, password });
      setSuccess(true);
    } catch (err) {
      if (err instanceof ApiRequestError) {
        setError(err.code === "UNAUTHORIZED" ? "Incorrect email or password." : err.message);
      } else {
        setError("Something went wrong. Please try again.");
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <>
      <AuthLayout tagline="A personal operating system for gig riders — earnings, vehicle and finances, all in one place.">
        <h1 className="font-display text-3xl text-ivory">Welcome back</h1>
        <p className="mt-2 text-sm text-stone">Sign in to continue to TripMeter.</p>

        <form onSubmit={onSubmit} className="mt-8 space-y-5">
          <div>
            <Label htmlFor="email">Email</Label>
            <Input
              id="email"
              type="email"
              autoComplete="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
            />
          </div>
          <div>
            <Label htmlFor="password">Password</Label>
            <Input
              id="password"
              type="password"
              autoComplete="current-password"
              required
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          </div>

          {error && <FieldError>{error}</FieldError>}

          <Button type="submit" size="lg" className="w-full" disabled={submitting || success}>
            {submitting ? "Signing in…" : "Sign in"}
          </Button>
        </form>

        <p className="mt-6 text-center text-sm text-stone">
          New to TripMeter?{" "}
          <Link to="/register" className="font-medium text-amber hover:text-amber-light">
            Create an account
          </Link>
        </p>
      </AuthLayout>

      <AnimatePresence>
        {success && (
          <motion.div
            className="fixed inset-0 z-50 flex flex-col items-center justify-center gap-4 bg-obsidian"
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            transition={{ duration: 0.25 }}
          >
            <motion.div
              className="flex h-16 w-16 items-center justify-center rounded-full bg-amber/15 text-amber"
              initial={{ scale: 0.5, opacity: 0 }}
              animate={{ scale: 1, opacity: 1 }}
              transition={{ type: "spring", stiffness: 260, damping: 18, delay: 0.1 }}
            >
              <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth={2.2}>
                <motion.path
                  d="M5 13l4 4L19 7"
                  strokeLinecap="round"
                  strokeLinejoin="round"
                  initial={{ pathLength: 0 }}
                  animate={{ pathLength: 1 }}
                  transition={{ duration: 0.4, delay: 0.3, ease: "easeOut" }}
                />
              </svg>
            </motion.div>
            <motion.p
              className="font-display text-xl text-ivory"
              initial={{ opacity: 0, y: 6 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ duration: 0.35, delay: 0.2 }}
            >
              Welcome back{profile?.displayName ? `, ${profile.displayName.split(" ")[0]}` : ""}.
            </motion.p>
          </motion.div>
        )}
      </AnimatePresence>
    </>
  );
}
