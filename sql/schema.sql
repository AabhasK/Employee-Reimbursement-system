DROP DATABASE IF EXISTS reimbursement_db;
CREATE DATABASE reimbursement_db;
USE reimbursement_db;

SOURCE sql/production-schema.sql
SOURCE sql/demo-seed.sql
SOURCE sql/demo-claims.sql
