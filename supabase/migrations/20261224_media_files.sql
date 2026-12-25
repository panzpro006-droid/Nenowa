-- NENOWA Media Engine — PostgreSQL / Supabase Migration
-- Reference SQL schema for deploying NENOWA's media_files table on Supabase PostgreSQL.
-- Note: The live AI Studio preview currently persists media metadata in Cloud Firestore
-- under the `mediaFiles` collection with hardened security rules.

create extension if not exists "pgcrypto";

create table if not exists public.media_files (
  id uuid primary key default gen_random_uuid(),
  owner_id uuid not null,
  provider text not null default 'cloudinary' check (provider in ('cloudinary', 'backblaze_b2', 'mux', 'local')),
  cloudinary_public_id text,
  cloudinary_asset_id text,
  resource_type text not null check (resource_type in ('image', 'video', 'raw')),
  delivery_type text not null default 'upload' check (delivery_type in ('upload', 'authenticated', 'private')),
  media_category text not null check (
    media_category in (
      'avatar', 'cover', 'post', 'story', 'video', 'music',
      'community', 'event', 'marketplace', 'chat', 'creator', 'group_icon', 'sticker'
    )
  ),
  original_filename text not null,
  mime_type text not null,
  file_size bigint not null default 0 check (file_size >= 0),
  width integer not null default 0,
  height integer not null default 0,
  duration numeric(10, 2) not null default 0,
  sha256 text,
  secure_url text not null,
  thumbnail_url text,
  visibility text not null default 'public' check (visibility in ('public', 'followers', 'private')),
  upload_status text not null default 'ready' check (upload_status in ('pending', 'ready', 'failed', 'deleted')),
  error_message text,
  -- Optional entity relationships
  post_id uuid null,
  story_id uuid null,
  video_id uuid null,
  music_track_id uuid null,
  message_id uuid null,
  community_id uuid null,
  event_id uuid null,
  marketplace_product_id uuid null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz null
);

-- Indexes for fast lookups, duplicate detection, and admin analytics
create index if not exists idx_media_files_owner on public.media_files (owner_id, created_at desc);
create index if not exists idx_media_files_category on public.media_files (media_category, upload_status);
create index if not exists idx_media_files_public_id on public.media_files (cloudinary_public_id) where cloudinary_public_id is not null;
create index if not exists idx_media_files_sha256 on public.media_files (owner_id, sha256) where deleted_at is null;
create index if not exists idx_media_files_post on public.media_files (post_id) where post_id is not null;
create index if not exists idx_media_files_story on public.media_files (story_id) where story_id is not null;
create index if not exists idx_media_files_message on public.media_files (message_id) where message_id is not null;

-- Row Level Security
alter table public.media_files enable row level security;

create policy "Public ready media is readable by everyone"
  on public.media_files for select
  using (visibility = 'public' and upload_status = 'ready' and deleted_at is null);

create policy "Owners can view all of their media"
  on public.media_files for select
  using (auth.uid() = owner_id);

create policy "Authenticated users can register own media"
  on public.media_files for insert
  with check (auth.uid() = owner_id);

create policy "Owners can update or soft-delete own media"
  on public.media_files for update
  using (auth.uid() = owner_id);

create policy "Owners can delete own media"
  on public.media_files for delete
  using (auth.uid() = owner_id);
