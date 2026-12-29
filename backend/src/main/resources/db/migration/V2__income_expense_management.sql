ALTER TABLE user_profiles ALTER COLUMN currency SET DEFAULT 'INR';
ALTER TABLE financial_preferences ALTER COLUMN currency SET DEFAULT 'INR';\nUPDATE user_profiles SET currency = 'INR' WHERE currency = 'USD';\nUPDATE financial_preferences SET currency = 'INR' WHERE currency = 'USD';

CREATE TABLE transaction_categories (
    id UUID PRIMARY KEY,
    user_id UUID REFERENCES users(id) ON DELETE CASCADE,
    name VARCHAR(60) NOT NULL,
    type VARCHAR(10) NOT NULL CHECK (type IN ('INCOME', 'EXPENSE')),
    color VARCHAR(20) NOT NULL DEFAULT '#7C927B',
    icon VARCHAR(40) NOT NULL DEFAULT 'circle',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_transaction_categories_owner ON transaction_categories(user_id, type);

CREATE TABLE financial_transactions (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    category_id UUID NOT NULL REFERENCES transaction_categories(id),
    type VARCHAR(10) NOT NULL CHECK (type IN ('INCOME', 'EXPENSE')),
    amount NUMERIC(14,2) NOT NULL CHECK (amount > 0),
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    description VARCHAR(120) NOT NULL,
    merchant VARCHAR(120),
    payment_method VARCHAR(40),
    transaction_date DATE NOT NULL,
    notes VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_financial_transactions_owner_date ON financial_transactions(user_id, transaction_date DESC);
CREATE INDEX idx_financial_transactions_owner_type_date ON financial_transactions(user_id, type, transaction_date DESC);

INSERT INTO transaction_categories (id, user_id, name, type, color, icon) VALUES
(gen_random_uuid(), NULL, 'Salary', 'INCOME', '#6E9B73', 'briefcase'),
(gen_random_uuid(), NULL, 'Business', 'INCOME', '#6E9B73', 'store'),
(gen_random_uuid(), NULL, 'Freelance', 'INCOME', '#6E9B73', 'laptop'),
(gen_random_uuid(), NULL, 'Investments', 'INCOME', '#6E9B73', 'trending-up'),
(gen_random_uuid(), NULL, 'Other income', 'INCOME', '#6E9B73', 'plus-circle'),
(gen_random_uuid(), NULL, 'Food & dining', 'EXPENSE', '#D58C73', 'utensils'),
(gen_random_uuid(), NULL, 'Transport', 'EXPENSE', '#D58C73', 'car'),
(gen_random_uuid(), NULL, 'Shopping', 'EXPENSE', '#D58C73', 'shopping-bag'),
(gen_random_uuid(), NULL, 'Housing & bills', 'EXPENSE', '#D58C73', 'house'),
(gen_random_uuid(), NULL, 'Health', 'EXPENSE', '#D58C73', 'heart-pulse'),
(gen_random_uuid(), NULL, 'Education', 'EXPENSE', '#D58C73', 'graduation-cap'),
(gen_random_uuid(), NULL, 'Entertainment', 'EXPENSE', '#D58C73', 'clapperboard'),
(gen_random_uuid(), NULL, 'EMI & debt', 'EXPENSE', '#D58C73', 'landmark'),
(gen_random_uuid(), NULL, 'Other expense', 'EXPENSE', '#D58C73', 'wallet');
