-- O user-service passou a gravar username e e-mail em minúsculas, porque o Keycloak entrega o
-- username em minúsculas ao SPI (keycloak-user-storage) e um "Alice" gravado com maiúscula nunca
-- conseguia logar. Esta migration normaliza o que já estava gravado.
-- Se existirem dois usuários que só diferem na caixa (ex.: "Alice" e "alice"), o UNIQUE falha e a
-- migration aborta de propósito: qual dos dois manter é decisão de quem opera o banco.
UPDATE users.tb_users
SET username = lower(username),
    email    = lower(email)
WHERE username <> lower(username)
   OR email <> lower(email);
