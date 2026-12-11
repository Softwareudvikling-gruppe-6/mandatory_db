-- Lets the generate endpoint link AI-created movies to catalog rows and junction tables.

GRANT SELECT ON mandatory_db.Genre TO 'app'@'%';
GRANT SELECT ON mandatory_db.Country TO 'app'@'%';
GRANT SELECT ON mandatory_db.Language TO 'app'@'%';
GRANT SELECT ON mandatory_db.ProductionCompany TO 'app'@'%';
GRANT SELECT ON mandatory_db.Franchise TO 'app'@'%';
GRANT INSERT ON mandatory_db.Genre TO 'app'@'%';
GRANT INSERT ON mandatory_db.Country TO 'app'@'%';
GRANT INSERT ON mandatory_db.Language TO 'app'@'%';
GRANT INSERT ON mandatory_db.ProductionCompany TO 'app'@'%';
GRANT INSERT ON mandatory_db.Franchise TO 'app'@'%';
GRANT INSERT ON mandatory_db.MovieGenre TO 'app'@'%';
GRANT INSERT ON mandatory_db.MovieCountry TO 'app'@'%';
GRANT INSERT ON mandatory_db.MovieLanguage TO 'app'@'%';
GRANT INSERT ON mandatory_db.MovieProductionCompany TO 'app'@'%';
GRANT INSERT ON mandatory_db.MovieRelation TO 'app'@'%';
GRANT INSERT ON mandatory_db.MovieCharacter TO 'app'@'%';

GRANT SELECT ON mandatory_db.Genre TO 'app_admin'@'%';
GRANT SELECT ON mandatory_db.Country TO 'app_admin'@'%';
GRANT SELECT ON mandatory_db.Language TO 'app_admin'@'%';
GRANT SELECT ON mandatory_db.ProductionCompany TO 'app_admin'@'%';
GRANT SELECT ON mandatory_db.Franchise TO 'app_admin'@'%';
GRANT INSERT ON mandatory_db.Genre TO 'app_admin'@'%';
GRANT INSERT ON mandatory_db.Country TO 'app_admin'@'%';
GRANT INSERT ON mandatory_db.Language TO 'app_admin'@'%';
GRANT INSERT ON mandatory_db.ProductionCompany TO 'app_admin'@'%';
GRANT INSERT ON mandatory_db.Franchise TO 'app_admin'@'%';
GRANT INSERT ON mandatory_db.MovieGenre TO 'app_admin'@'%';
GRANT INSERT ON mandatory_db.MovieCountry TO 'app_admin'@'%';
GRANT INSERT ON mandatory_db.MovieLanguage TO 'app_admin'@'%';
GRANT INSERT ON mandatory_db.MovieProductionCompany TO 'app_admin'@'%';
GRANT INSERT ON mandatory_db.MovieRelation TO 'app_admin'@'%';
GRANT INSERT ON mandatory_db.MovieCharacter TO 'app_admin'@'%';
