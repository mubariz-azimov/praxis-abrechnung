-- DEMO USERS FOR LOCAL USE ONLY. Passwords (BCrypt-hashed here): praxis1-demo, pruefer1-demo, admin-demo.
insert into app_user (username, password_hash, role, email) values
    ('praxis1',  '$2a$10$7A3z..oA9.LhqPO5/G3v4u9GY2ugyuk.MSBeaDV2GeTt4rdabxYhO', 'PRACTICE', 'praxis1@praxis.example'),
    ('pruefer1', '$2a$10$RqTc5g55DngTJFIPhkAFMOiNMWemmGv6XuwUk6ed9t/QkFSdgWRqu', 'REVIEWER', 'pruefer1@abrechnungsstelle.example'),
    ('admin',    '$2a$10$wKHtPB.7L0jAs7LSNjjN7.u9uYsIvL9AXE.o0dxwy9qW3nK4yiXri', 'ADMIN',    'admin@abrechnungsstelle.example');
