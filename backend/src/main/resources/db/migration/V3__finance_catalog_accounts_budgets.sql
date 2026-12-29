-- Repair/seed the shared category catalogue for databases where V2 was
-- applied before its seed data was present. This migration is safe to rerun.
INSERT INTO transaction_categories (id, user_id, name, type, color, icon)
SELECT gen_random_uuid(), NULL, seed.name, seed.type, seed.color, seed.icon
FROM (VALUES
  ('Salary', 'INCOME', '#6E9B73', 'briefcase'),
  ('Business', 'INCOME', '#6E9B73', 'store'),
  ('Freelance', 'INCOME', '#6E9B73', 'laptop'),
  ('Investments', 'INCOME', '#6E9B73', 'trending-up'),
  ('Rental income', 'INCOME', '#6E9B73', 'house'),
  ('Other income', 'INCOME', '#6E9B73', 'plus-circle'),
  ('Food & dining', 'EXPENSE', '#D58C73', 'utensils'),
  ('Transport', 'EXPENSE', '#D58C73', 'car'),
  ('Shopping', 'EXPENSE', '#D58C73', 'shopping-bag'),
  ('Housing & bills', 'EXPENSE', '#D58C73', 'house'),
  ('Health', 'EXPENSE', '#D58C73', 'heart-pulse'),
  ('Education', 'EXPENSE', '#D58C73', 'graduation-cap'),
  ('Entertainment', 'EXPENSE', '#D58C73', 'clapperboard'),
  ('EMI & debt', 'EXPENSE', '#D58C73', 'landmark'),
  ('Insurance', 'EXPENSE', '#D58C73', 'shield-check'),
  ('Travel', 'EXPENSE', '#D58C73', 'plane'),
  ('Other expense', 'EXPENSE', '#D58C73', 'wallet')
) AS seed(name, type, color, icon)
WHERE NOT EXISTS (
  SELECT 1 FROM transaction_categories existing
  WHERE existing.user_id IS NULL
    AND lower(existing.name) = lower(seed.name)
    AND existing.type = seed.type
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_transaction_categories_global_name_type
  ON transaction_categories (lower(name), type)
  WHERE user_id IS NULL;

CREATE TABLE IF NOT EXISTS financial_accounts (
  id UUID PRIMARY KEY,
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  name VARCHAR(80) NOT NULL,
  type VARCHAR(24) NOT NULL CHECK (type IN ('BANK','CASH','WALLET','CREDIT_CARD','INVESTMENT','OTHER')),
  institution VARCHAR(100),
  opening_balance NUMERIC(14,2) NOT NULL DEFAULT 0,
  currency VARCHAR(3) NOT NULL DEFAULT 'INR',
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_financial_accounts_user ON financial_accounts(user_id, is_active);

CREATE TABLE IF NOT EXISTS monthly_budgets (
  id UUID PRIMARY KEY,
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  category_id UUID NOT NULL REFERENCES transaction_categories(id),
  month DATE NOT NULL,
  amount NUMERIC(14,2) NOT NULL CHECK (amount > 0),
  currency VARCHAR(3) NOT NULL DEFAULT 'INR',
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  CONSTRAINT uq_monthly_budget_user_category_month UNIQUE(user_id, category_id, month)
);
CREATE INDEX IF NOT EXISTS idx_monthly_budgets_user_month ON monthly_budgets(user_id, month);
