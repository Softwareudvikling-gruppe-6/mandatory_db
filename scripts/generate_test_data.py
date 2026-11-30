"""Generate deterministic synthetic movie-domain seed data for Flyway (MySQL)."""
"""py scripts/generate_test_data.py"""
from pathlib import Path
import argparse
import random
from datetime import date

rng = random.Random(42)
lines = ['-- Generated synthetic development data; seed 42.', '-- Do not modify after Flyway has applied this migration.']
counts = {}
class Ref(str): pass

def sql(v):
    if isinstance(v, Ref): return str(v)
    if v is None: return 'NULL'
    if isinstance(v, bool): return 'TRUE' if v else 'FALSE'
    if isinstance(v, (int, float)): return str(v)
    return "'" + str(v).replace("'", "''") + "'"

def add(table, columns, values, key=None):
    lines.append(f"INSERT INTO `{table}` ({', '.join('`'+c+'`' for c in columns.split())}) VALUES ({', '.join(map(sql, values))});")
    counts[table] = counts.get(table, 0) + 1
    if key:
        var = Ref('@seed_' + key)
        lines.append(f'SET {var} = LAST_INSERT_ID();')
        return var

def lookup(table, key, column, value):
    return Ref(f'(SELECT `{key}` FROM `{table}` WHERE `{column}` = {sql(value)})')

# Use existing reference data, without assuming numeric IDs.
regions = [('Denmark','da','Danish'), ('United States','en','English'), ('United Kingdom','en','English'), ('France','fr','French')]
first = ['Anna','Noah','Clara','Elias','Maya','Oscar','Sofia','Leo','Nora','Julian','Eva','Theo','Alice','Louis','Emma','Hugo','Mila','Felix','Laura','Victor']
last = ['Bennett','Moreau','Larsen','Reed','Morgan','Dubois','Hansen','Foster','Blake','Martin','Ellis','Stone','Laurent','Brooks','Wells','Parker','Jensen','Cole','Hayes','Miller']
names = [(a,b) for a in first for b in last]; rng.shuffle(names)
people = []
for i,(a,b) in enumerate(names[:300]):
    people.append(add('Person','first_name last_name birth_date biography',[a,b,f'{rng.randint(1950,1985)}-{rng.randint(1,12):02d}-{rng.randint(1,28):02d}','Fictional film industry professional.'],f'p{i}'))
users=[]
for i,(a,b) in enumerate(names[300:400]):
    username=f'seed11_{a.lower()}_{b.lower()}'
    users.append(add('AppUser','username email password_hash is_active',[username,username+'@example.invalid','!disabled-seed-account',False],f'u{i}'))
companies=[]
for i in range(100):
    a,b=names[i]; country,_,_=regions[i%4]
    companies.append(add('ProductionCompany','name founded_year country_id',[f'{a} {b} Pictures (Seed)',rng.randint(1920,1989),lookup('Country','country_id','name',country)],f'co{i}'))

# 100 fictional franchises, each with two connected films.
adjectives=['Silent','Northern','Hidden','Golden','Last','Lost','Midnight','Winter','Blue','Distant']
nouns=['Harbor','Signal','Garden','Horizon','River','Station','Island','Road','Echo','City']
premises={'Drama':'A family confronts a long-buried secret.', 'Crime':'An investigator follows a trail of missing evidence.', 'Science Fiction':'A crew discovers an unexpected signal.', 'Thriller':'A witness races to uncover the truth.', 'Comedy':'An unlikely team navigates a series of misunderstandings.'}
movies=[]
for i,(a,b) in enumerate((a,b) for a in adjectives for b in nouns):
    title=f'{a} {b}'; genre=list(premises)[i%5]; country,lang,langname=regions[i%4]
    franchise=add('Franchise','name description',[title+' (Seed Series)',f'Fictional {genre.lower()} film series.'],f'f{i}')
    previous=None
    for part in range(2):
        j=i*2+part; year=2000+i%20+part*2
        movie=add('Movie','title original_title description release_date runtime_minutes age_rating budget revenue franchise_id',[title+(' II' if part else '')+' (Seed)',None,premises[genre] if not part else 'The protagonists face the consequences of their earlier choices.',str(date(year,1+i%12,1+i%27)),rng.randint(85,155),'15' if genre in ('Crime','Thriller') else '12',rng.randint(2,30)*1000000,rng.randint(1,90)*1000000,franchise],f'm{j}')
        movies.append(movie)
        add('MovieGenre','movie_id genre_id',[movie,lookup('Genre','genre_id','name',genre)])
        add('MovieCountry','movie_id country_id',[movie,lookup('Country','country_id','name',country)])
        add('MovieLanguage','movie_id language_id is_original_language',[movie,lookup('Language','language_id','language_code',lang),True])
        add('MovieProductionCompany','movie_id company_id',[movie,companies[i]])
        for k,role in enumerate(['DIRECTOR','WRITER','COMPOSER']):
            add('MoviePerson','movie_id person_id role_type',[movie,people[(i*3+k)%300],role])
        for k in range(2):
            aa,bb=names[(i*2+k)%300]
            character=add('MovieCharacter','name description',[f'{aa} {bb}',f'Fictional character in {title}.'],f'ch{j}_{k}') if not part else Ref(f'@seed_ch{j-1}_{k}')
            add('MovieCharacterCasting','movie_id character_id person_id billing_order',[movie,character,people[(i*2+k+100)%300],k+1])
        if previous is not None: add('MovieRelation','movie_id related_movie_id relation_type',[movie,previous,'SEQUEL'])
        previous=movie
        if part==0:
            award=lookup('Award','award_id','name','Academy Awards')
            add('AwardNomination','award_id movie_id person_id category award_year is_winner',[award,movie,None,'Best Picture',year+1,False])
            add('AwardNomination','award_id movie_id person_id category award_year is_winner',[award,movie,people[i*3],'Best Director',year+1,False])

reviews=[('Strong performances','The performances made the central conflict convincing.',8.0),('Mixed feelings','The premise was interesting, but the pacing felt uneven.',6.0),('Memorable atmosphere','The cinematography and score worked particularly well.',9.0),('Not quite there','The ending felt rushed despite a promising setup.',4.5)]
for i,user in enumerate(users):
    selected=rng.sample(movies,5)
    for k,movie in enumerate(selected):
        title,body,score=rng.choice(reviews)
        add('Rating','user_id movie_id score',[user,movie,score])
        if k<3: add('Review','user_id movie_id title review_text contains_spoilers',[user,movie,title,body,False])
    wl=add('Watchlist','user_id name description is_public',[user,'Weekend watchlist','Films to watch next.',i%3==0],f'w{i}')
    for movie in rng.sample(movies,5): add('WatchlistMovie','watchlist_id movie_id',[wl,movie])

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--output',type=Path,default=Path('backend/src/main/resources/db/migration/V10__extended_test_data.sql'))
    args=parser.parse_args()
    args.output.parent.mkdir(parents=True,exist_ok=True)
    with args.output.open('x',encoding='utf-8',newline='\n') as f: f.write('\n'.join(lines)+'\n')
    print(f'Created {args.output}')
    for table,n in counts.items(): print(f'{table}: {n} new rows')

if __name__=='__main__': main()