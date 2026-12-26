CREATE TABLE accounts (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    full_name text NOT NULL,
    email text UNIQUE NOT NULL CHECK (email = lower(email)),
    phone text NOT NULL,
    city text NOT NULL,
    address text NOT NULL DEFAULT '',
    password_hash text NOT NULL,
    role text NOT NULL CHECK (role IN ('customer', 'worker', 'admin')),
    active boolean NOT NULL DEFAULT true,
    avatar uuid,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX accounts_role_idx ON accounts(role, created_at);

CREATE TABLE sessions (
    token_hash text PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    expires_at timestamptz NOT NULL
);
CREATE INDEX sessions_user_idx ON sessions(user_id);
CREATE INDEX sessions_expiry_idx ON sessions(expires_at);

CREATE TABLE password_resets (
    token_hash text PRIMARY KEY,
    user_id uuid UNIQUE NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    expires_at timestamptz NOT NULL
);

CREATE TABLE auth_limits (
    key text PRIMARY KEY,
    hits integer NOT NULL,
    expires_at timestamptz NOT NULL
);

CREATE TABLE categories (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name text UNIQUE NOT NULL
);

CREATE TABLE worker_profiles (
    user_id uuid PRIMARY KEY REFERENCES accounts(id),
    category_id uuid NOT NULL REFERENCES categories(id),
    experience integer NOT NULL CHECK (experience BETWEEN 0 AND 80),
    skills text[] NOT NULL CHECK (cardinality(skills) > 0),
    bio text NOT NULL,
    rate numeric(12,2) NOT NULL DEFAULT 0 CHECK (rate >= 0),
    availability text NOT NULL DEFAULT 'available' CHECK (availability IN ('available', 'busy')),
    verification text NOT NULL DEFAULT 'not_submitted' CHECK (verification IN ('not_submitted', 'pending', 'in_review', 'approved', 'rejected')),
    notify_requests boolean NOT NULL DEFAULT true,
    notify_messages boolean NOT NULL DEFAULT true
);
CREATE INDEX worker_discovery_idx ON worker_profiles(verification, category_id, availability);

CREATE TABLE bookings (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    reference bigint GENERATED ALWAYS AS IDENTITY UNIQUE,
    customer_id uuid NOT NULL REFERENCES accounts(id),
    worker_id uuid NOT NULL REFERENCES worker_profiles(user_id),
    category_id uuid NOT NULL REFERENCES categories(id),
    title text NOT NULL,
    description text NOT NULL,
    location text NOT NULL,
    preferred_at timestamptz NOT NULL,
    budget numeric(12,2) CHECK (budget >= 0),
    status text NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'accepted', 'in_progress', 'completed', 'confirmed', 'cancelled', 'rejected')),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CHECK (customer_id <> worker_id)
);
CREATE INDEX bookings_customer_idx ON bookings(customer_id, status, created_at DESC);
CREATE INDEX bookings_worker_idx ON bookings(worker_id, status, created_at DESC);

CREATE TABLE booking_events (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    booking_id uuid NOT NULL REFERENCES bookings(id),
    actor_id uuid NOT NULL REFERENCES accounts(id),
    status text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX booking_events_booking_idx ON booking_events(booking_id, id);

CREATE TABLE reviews (
    booking_id uuid PRIMARY KEY REFERENCES bookings(id),
    worker_id uuid NOT NULL REFERENCES worker_profiles(user_id),
    customer_id uuid NOT NULL REFERENCES accounts(id),
    rating integer NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX reviews_worker_idx ON reviews(worker_id, created_at DESC);

CREATE TABLE favorites (
    customer_id uuid REFERENCES accounts(id) ON DELETE CASCADE,
    worker_id uuid REFERENCES worker_profiles(user_id),
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (customer_id, worker_id)
);

CREATE TABLE verifications (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    worker_id uuid NOT NULL REFERENCES worker_profiles(user_id),
    status text NOT NULL CHECK (status IN ('pending', 'in_review', 'approved', 'rejected')),
    reason text,
    reviewer_id uuid REFERENCES accounts(id),
    reviewed_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX verifications_open_idx ON verifications(worker_id) WHERE status IN ('pending', 'in_review');
CREATE INDEX verifications_queue_idx ON verifications(status, created_at);

CREATE TABLE media (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id uuid NOT NULL REFERENCES accounts(id),
    purpose text NOT NULL CHECK (purpose IN ('avatar', 'portfolio', 'booking', 'government_id', 'certificate')),
    booking_id uuid REFERENCES bookings(id),
    verification_id uuid REFERENCES verifications(id),
    title text NOT NULL DEFAULT '',
    mime text NOT NULL,
    content bytea NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    CHECK (octet_length(content) BETWEEN 1 AND CASE WHEN purpose IN ('government_id', 'certificate') THEN 10485760 ELSE 5242880 END),
    CHECK ((purpose = 'booking') = (booking_id IS NOT NULL)),
    CHECK ((purpose IN ('government_id', 'certificate')) = (verification_id IS NOT NULL))
);
ALTER TABLE accounts ADD CONSTRAINT accounts_avatar_fk FOREIGN KEY (avatar) REFERENCES media(id) ON DELETE SET NULL;
CREATE INDEX media_owner_idx ON media(owner_id, purpose, created_at DESC);
CREATE INDEX media_booking_idx ON media(booking_id);
CREATE INDEX media_verification_idx ON media(verification_id);

CREATE TABLE messages (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    booking_id uuid NOT NULL REFERENCES bookings(id),
    sender_id uuid NOT NULL REFERENCES accounts(id),
    body text NOT NULL CHECK (length(body) BETWEEN 1 AND 2000),
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX messages_booking_idx ON messages(booking_id, id DESC);

CREATE TABLE message_reads (
    booking_id uuid REFERENCES bookings(id),
    user_id uuid REFERENCES accounts(id),
    last_read bigint NOT NULL,
    PRIMARY KEY (booking_id, user_id)
);

CREATE TABLE notifications (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES accounts(id),
    kind text NOT NULL,
    booking_id uuid REFERENCES bookings(id),
    read_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX notifications_user_idx ON notifications(user_id, id DESC);

CREATE TABLE payments (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    booking_id uuid UNIQUE NOT NULL REFERENCES bookings(id),
    amount numeric(12,2) NOT NULL CHECK (amount > 0),
    currency text NOT NULL DEFAULT 'ETB' CHECK (currency = 'ETB'),
    provider text NOT NULL,
    provider_reference text UNIQUE,
    status text NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'paid', 'failed')),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

INSERT INTO categories(name) VALUES
    ('Plumber'), ('Electrician'), ('Carpenter'), ('Painter'), ('Mason'),
    ('Welder'), ('Mechanic'), ('Cleaner'), ('Gardener'), ('Handyman'),
    ('Tiler'), ('Roofer'), ('Locksmith'), ('HVAC Technician'), ('Solar Technician'),
    ('CCTV Installer'), ('Network Technician'), ('Appliance Repair'), ('Furniture Assembly'),
    ('Pest Control'), ('Glass Installer');
