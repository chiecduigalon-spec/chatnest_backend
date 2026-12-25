-- ALTER TABLE rooms RENAME COLUMN creatorId TO creator_id;
-- ALTER TABLE rooms RENAME COLUMN ownerNickname TO owner_nickname;
DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_name = 'rooms'
          AND column_name = 'creatorid'
    ) THEN
        ALTER TABLE rooms RENAME COLUMN creatorid TO creator_id;
    END IF;

    IF EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_name = 'rooms'
          AND column_name = 'ownernickname'
    ) THEN
        ALTER TABLE rooms RENAME COLUMN ownernickname TO owner_nickname;
    END IF;
END $$;